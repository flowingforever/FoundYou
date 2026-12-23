package pro.fazeclan.river.foundyou.command

import com.mojang.brigadier.Command
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.casual.arcade.commands.CommandTree
import net.casual.arcade.commands.utils.argument
import net.casual.arcade.commands.utils.literal
import net.casual.arcade.commands.utils.requiresPermission
import net.casual.arcade.minigame.utils.MinigameUtils.getMinigame
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.arguments.BooleanArgument
import net.minecraft.commands.arguments.DoubleArgument
import net.minecraft.commands.arguments.EntityArgument
import net.minecraft.commands.arguments.StringArgument
import net.minecraft.commands.suggestions.SuggestionProviders
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.permissions.PermissionLevel
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.command.arguments.RoleArgument
import pro.fazeclan.river.foundyou.config.FoundYouConfig
import pro.fazeclan.river.foundyou.room.RoomManager
import pro.fazeclan.river.foundyou.util.FormattingUtil
import pro.fazeclan.river.foundyou.util.TextUtil

object RoomCommand {

    private val JOINABLE_HOSTS = SuggestionProviders.serverOnly { server, ctx, builder ->
        val player = ctx.source.entity()
        if (player is ServerPlayer) {
            RoomManager.joinableHostNamesFor(server, player).forEach { builder.suggest(it) }
        }
        builder.buildFuture()
    }

    private val INVITED_HOSTS = SuggestionProviders.serverOnly { server, ctx, builder ->
        val player = ctx.source.entity()
        if (player is ServerPlayer) {
            RoomManager.invitedHostNamesFor(server, player).forEach { builder.suggest(it) }
        }
        builder.buildFuture()
    }

    private val KICKABLE_PLAYERS = SuggestionProviders.serverOnly { _, ctx, builder ->
        val player = ctx.source.entity()
        val room = if (player is ServerPlayer) RoomManager.getRoomByHost(player.uuid) else null
        room?.allPlayers()?.filter { it.uuid != player!!.uuid }?.forEach { builder.suggest(it.scoreboardName) }
        builder.buildFuture()
    }

    private val HUNTER_VALUES = SuggestionProviders.serverOnly { _, ctx, builder ->
        builder.suggest("auto")
        val player = ctx.source.entity()
        val room = if (player is ServerPlayer) RoomManager.getRoomByHost(player.uuid) else null
        if (room != null) {
            val maxHunters = room.allPlayers().size - 1
            for (count in 1..maxHunters) {
                builder.suggest(count.toString())
            }
        }
        builder.buildFuture()
    }

    private val ABILITY_IDS = SuggestionProviders.serverOnly { _, _, builder ->
        FoundYou.abilityManager.registry.keys.forEach { builder.suggest(it.path) }
        builder.buildFuture()
    }

    private val ROLE_MAX_PLAYER_VALUES = SuggestionProviders.serverOnly { _, _, builder ->
        builder.suggest("default")
        builder.suggest("-1")
        builder.suggest("1")
        builder.suggest("2")
        builder.suggest("3")
        builder.buildFuture()
    }

    private val ABILITY_SETTINGS = SuggestionProviders.serverOnly { _, ctx, builder ->
        val abilityArg = runCatching { StringArgument.getString(ctx, "ability") }.getOrNull()
        val ability = abilityArg?.let { FoundYou.abilityManager.getAbility(it) }
        ability?.listConfigPrimitives()?.keys?.forEach { builder.suggest(it) }
        builder.buildFuture()
    }

    private val ABILITY_SETTING_VALUES = SuggestionProviders.serverOnly { _, ctx, builder ->
        builder.suggest("default")
        val abilityArg = runCatching { StringArgument.getString(ctx, "ability") }.getOrNull()
        val settingArg = runCatching { StringArgument.getString(ctx, "setting") }.getOrNull()
        val ability = abilityArg?.let { FoundYou.abilityManager.getAbility(it) }
        if (ability != null && settingArg != null) {
            val primitive = ability.getConfigPrimitive(settingArg)
            if (primitive != null) {
                if (primitive.isBoolean) {
                    builder.suggest("true")
                    builder.suggest("false")
                } else {
                    builder.suggest(primitive.asString)
                }
            }
        }
        builder.buildFuture()
    }

    fun command(): LiteralArgumentBuilder<CommandSourceStack> {
        return CommandTree.buildLiteral("room") {
            literal("create") {
                executes { ctx ->
                    val player = ctx.source.playerOrException
                    if (RoomManager.isHost(player) || player.getMinigame() != null) {
                        player.sendSystemMessage(
                            TextUtil.formatLangFor(player, "foundyou.command.room.already_in_minigame")
                        )
                        return@executes Command.SINGLE_SUCCESS
                    }

                    RoomManager.createRoom(ctx.source.server, player)
                    player.sendSystemMessage(
                        TextUtil.formatLangFor(player, "foundyou.command.room.created")
                    )
                    Command.SINGLE_SUCCESS
                }
            }

            literal("disband") {
                executes { ctx ->
                    val host = ctx.source.playerOrException
                    val room = RoomManager.getRoomByHost(host.uuid)
                    if (room == null) {
                        host.sendSystemMessage(
                            TextUtil.formatLangFor(host, "foundyou.command.room.not_host")
                        )
                        return@executes Command.SINGLE_SUCCESS
                    }

                    val members = room.allPlayers()
                    RoomManager.disbandRoom(ctx.source.server, room)

                    for (member in members) {
                        if (member.uuid == host.uuid) {
                            member.sendSystemMessage(
                                TextUtil.formatLangFor(member, "foundyou.command.room.disbanded_host")
                            )
                        } else {
                            member.sendSystemMessage(
                                TextUtil.formatLangFor(
                                    member,
                                    "foundyou.command.room.disbanded_member",
                                    FormattingUtil.unparsed("host", host.scoreboardName)
                                )
                            )
                        }
                    }
                    Command.SINGLE_SUCCESS
                }
            }

            literal("invite") {
                argument("player", EntityArgument.player()) {
                    executes { ctx ->
                        val host = ctx.source.playerOrException
                        val room = RoomManager.getRoomByHost(host.uuid)
                        if (room == null) {
                            host.sendSystemMessage(
                                TextUtil.formatLangFor(host, "foundyou.command.room.not_host")
                            )
                            return@executes Command.SINGLE_SUCCESS
                        }

                        val target = EntityArgument.getPlayer(ctx, "player")
                        if (target.uuid == host.uuid) {
                            host.sendSystemMessage(
                                TextUtil.formatLangFor(host, "foundyou.command.room.invite_self")
                            )
                            return@executes Command.SINGLE_SUCCESS
                        }
                        if (room.hasPlayer(target)) {
                            host.sendSystemMessage(
                                TextUtil.formatLangFor(
                                    host,
                                    "foundyou.command.room.target_already_in_room",
                                    FormattingUtil.unparsed("player", target.scoreboardName)
                                )
                            )
                            return@executes Command.SINGLE_SUCCESS
                        }
                        if (target.getMinigame() != null) {
                            host.sendSystemMessage(
                                TextUtil.formatLangFor(
                                    host,
                                    "foundyou.command.room.target_in_minigame",
                                    FormattingUtil.unparsed("player", target.scoreboardName)
                                )
                            )
                            return@executes Command.SINGLE_SUCCESS
                        }

                        RoomManager.invite(room, target)
                        host.sendSystemMessage(
                            TextUtil.formatLangFor(
                                host,
                                "foundyou.command.room.invite_sent",
                                FormattingUtil.unparsed("player", target.scoreboardName)
                            )
                        )
                        val hostName = host.scoreboardName
                        target.sendSystemMessage(
                            TextUtil.formatLangFor(
                                target,
                                "foundyou.command.room.invite_received",
                                FormattingUtil.unparsed("host", hostName),
                                FormattingUtil.parsed(
                                    "accept",
                                    "<click:run_command:'/foundyou room accept $hostName'><hover:show_text:'<green>Click to accept invite</green>'><green><b>[Accept]</b></green></hover></click>"
                                )
                            )
                        )
                        Command.SINGLE_SUCCESS
                    }
                }
            }

            literal("accept") {
                argument("host", StringArgument.word()) {
                    suggests(INVITED_HOSTS)
                    executes { ctx ->
                        val player = ctx.source.playerOrException
                        if (RoomManager.isHost(player) || player.getMinigame() != null) {
                            player.sendSystemMessage(
                                TextUtil.formatLangFor(player, "foundyou.command.room.already_in_minigame")
                            )
                            return@executes Command.SINGLE_SUCCESS
                        }

                        val hostName = StringArgument.getString(ctx, "host")
                        val room = RoomManager.getRoomByHostName(ctx.source.server, hostName)
                        if (room == null) {
                            player.sendSystemMessage(
                                TextUtil.formatLangFor(
                                    player,
                                    "foundyou.command.room.not_found",
                                    FormattingUtil.unparsed("host", hostName)
                                )
                            )
                            return@executes Command.SINGLE_SUCCESS
                        }
                        if (!RoomManager.consumeInvite(player.uuid, room.id)) {
                            player.sendSystemMessage(
                                TextUtil.formatLangFor(
                                    player,
                                    "foundyou.command.room.no_invite",
                                    FormattingUtil.unparsed("host", hostName)
                                )
                            )
                            return@executes Command.SINGLE_SUCCESS
                        }

                        room.addPlayer(player)
                        ctx.source.server.commands.sendCommands(player)
                        player.sendSystemMessage(
                            TextUtil.formatLangFor(
                                player,
                                "foundyou.command.room.joined",
                                FormattingUtil.unparsed("host", hostName)
                            )
                        )
                        ctx.source.server.playerList.getPlayer(room.hostUuid)?.let { host ->
                            host.sendSystemMessage(
                                TextUtil.formatLangFor(
                                    host,
                                    "foundyou.command.room.player_joined",
                                    FormattingUtil.unparsed("player", player.scoreboardName)
                                )
                            )
                        }
                        Command.SINGLE_SUCCESS
                    }
                }
            }

            literal("kick") {
                argument("player", EntityArgument.player()) {
                    suggests(KICKABLE_PLAYERS)
                    executes { ctx ->
                        val host = ctx.source.playerOrException
                        val room = RoomManager.getRoomByHost(host.uuid)
                        if (room == null) {
                            host.sendSystemMessage(
                                TextUtil.formatLangFor(host, "foundyou.command.room.not_host")
                            )
                            return@executes Command.SINGLE_SUCCESS
                        }

                        val target = EntityArgument.getPlayer(ctx, "player")
                        if (target.uuid == host.uuid) {
                            host.sendSystemMessage(
                                TextUtil.formatLangFor(host, "foundyou.command.room.kick_self")
                            )
                            return@executes Command.SINGLE_SUCCESS
                        }
                        if (!room.hasPlayer(target)) {
                            host.sendSystemMessage(
                                TextUtil.formatLangFor(
                                    host,
                                    "foundyou.command.room.target_not_in_room",
                                    FormattingUtil.unparsed("player", target.scoreboardName)
                                )
                            )
                            return@executes Command.SINGLE_SUCCESS
                        }

                        room.kickPlayer(target)
                        ctx.source.server.commands.sendCommands(target)
                        target.sendSystemMessage(
                            TextUtil.formatLangFor(
                                target,
                                "foundyou.command.room.kicked_self",
                                FormattingUtil.unparsed("host", host.scoreboardName)
                            )
                        )
                        host.sendSystemMessage(
                            TextUtil.formatLangFor(
                                host,
                                "foundyou.command.room.kicked_other",
                                FormattingUtil.unparsed("player", target.scoreboardName)
                            )
                        )
                        Command.SINGLE_SUCCESS
                    }
                }
            }

            literal("settings") {
                executes { ctx ->
                    val host = ctx.source.playerOrException
                    val room = RoomManager.getRoomByHost(host.uuid)
                    if (room == null) {
                        host.sendSystemMessage(
                            TextUtil.formatLangFor(host, "foundyou.command.room.not_host")
                        )
                        return@executes Command.SINGLE_SUCCESS
                    }

                    val settings = room.settings
                    host.sendSystemMessage(
                        TextUtil.formatLangFor(
                            host,
                            "foundyou.command.room.settings.list",
                            FormattingUtil.unparsed("open", settings.open),
                            FormattingUtil.unparsed("friendly_fire", settings.effectiveFriendlyFire()),
                            FormattingUtil.unparsed("role_chance_dividend", settings.effectiveRoleChanceDividend()),
                            FormattingUtil.unparsed("hunters", settings.hunters?.toString() ?: "auto")
                        )
                    )
                    Command.SINGLE_SUCCESS
                }

                literal("open") {
                    argument("value", BooleanArgument.bool()) {
                        executes { ctx ->
                            val host = ctx.source.playerOrException
                            val room = RoomManager.getRoomByHost(host.uuid)
                            if (room == null) {
                                host.sendSystemMessage(
                                    TextUtil.formatLangFor(host, "foundyou.command.room.not_host")
                                )
                                return@executes Command.SINGLE_SUCCESS
                            }

                            val value = BooleanArgument.getBool(ctx, "value")
                            room.settings.open = value
                            host.sendSystemMessage(
                                TextUtil.formatLangFor(
                                    host,
                                    "foundyou.command.room.settings.updated",
                                    FormattingUtil.unparsed("setting", "open"),
                                    FormattingUtil.unparsed("value", value)
                                )
                            )
                            Command.SINGLE_SUCCESS
                        }
                    }
                }

                literal("friendly_fire") {
                    argument("value", BooleanArgument.bool()) {
                        executes { ctx ->
                            val host = ctx.source.playerOrException
                            val room = RoomManager.getRoomByHost(host.uuid)
                            if (room == null) {
                                host.sendSystemMessage(
                                    TextUtil.formatLangFor(host, "foundyou.command.room.not_host")
                                )
                                return@executes Command.SINGLE_SUCCESS
                            }

                            val value = BooleanArgument.getBool(ctx, "value")
                            room.settings.friendlyFire = value
                            host.sendSystemMessage(
                                TextUtil.formatLangFor(
                                    host,
                                    "foundyou.command.room.settings.updated",
                                    FormattingUtil.unparsed("setting", "friendly_fire"),
                                    FormattingUtil.unparsed("value", value)
                                )
                            )
                            Command.SINGLE_SUCCESS
                        }
                    }
                }

                literal("role_chance_dividend") {
                    argument("value", DoubleArgument.doubleArg(0.01)) {
                        executes { ctx ->
                            val host = ctx.source.playerOrException
                            val room = RoomManager.getRoomByHost(host.uuid)
                            if (room == null) {
                                host.sendSystemMessage(
                                    TextUtil.formatLangFor(host, "foundyou.command.room.not_host")
                                )
                                return@executes Command.SINGLE_SUCCESS
                            }

                            val value = DoubleArgument.getDouble(ctx, "value")
                            room.settings.roleChanceDividend = value
                            host.sendSystemMessage(
                                TextUtil.formatLangFor(
                                    host,
                                    "foundyou.command.room.settings.updated",
                                    FormattingUtil.unparsed("setting", "role_chance_dividend"),
                                    FormattingUtil.unparsed("value", value)
                                )
                            )
                            Command.SINGLE_SUCCESS
                        }
                    }
                }

                literal("hunters") {
                    argument("value", StringArgument.word()) {
                        suggests(HUNTER_VALUES)
                        executes { ctx ->
                            val host = ctx.source.playerOrException
                            val room = RoomManager.getRoomByHost(host.uuid)
                            if (room == null) {
                                host.sendSystemMessage(
                                    TextUtil.formatLangFor(host, "foundyou.command.room.not_host")
                                )
                                return@executes Command.SINGLE_SUCCESS
                            }

                            val raw = StringArgument.getString(ctx, "value")
                            if (raw.equals("auto", ignoreCase = true)) {
                                room.settings.hunters = null
                                host.sendSystemMessage(
                                    TextUtil.formatLangFor(
                                        host,
                                        "foundyou.command.room.settings.updated",
                                        FormattingUtil.unparsed("setting", "hunters"),
                                        FormattingUtil.unparsed("value", "auto")
                                    )
                                )
                                return@executes Command.SINGLE_SUCCESS
                            }

                            val maxHunters = room.allPlayers().size - 1
                            if (maxHunters < 1) {
                                host.sendSystemMessage(
                                    TextUtil.formatLangFor(host, "foundyou.command.room.settings.hunters_need_players")
                                )
                                return@executes Command.SINGLE_SUCCESS
                            }

                            val count = raw.toIntOrNull()
                            if (count == null || count !in 1..maxHunters) {
                                host.sendSystemMessage(
                                    TextUtil.formatLangFor(
                                        host,
                                        "foundyou.command.room.settings.hunters_invalid",
                                        FormattingUtil.unparsed("max", maxHunters)
                                    )
                                )
                                return@executes Command.SINGLE_SUCCESS
                            }

                            room.settings.hunters = count
                            host.sendSystemMessage(
                                TextUtil.formatLangFor(
                                    host,
                                    "foundyou.command.room.settings.updated",
                                    FormattingUtil.unparsed("setting", "hunters"),
                                    FormattingUtil.unparsed("value", count)
                                )
                            )
                            Command.SINGLE_SUCCESS
                        }
                    }
                }

                literal("ability") {
                    argument("ability", StringArgument.word()) {
                        suggests(ABILITY_IDS)

                        literal("reset") {
                            executes { ctx ->
                                val host = ctx.source.playerOrException
                                val room = RoomManager.getRoomByHost(host.uuid)
                                if (room == null) {
                                    host.sendSystemMessage(
                                        TextUtil.formatLangFor(host, "foundyou.command.room.not_host")
                                    )
                                    return@executes Command.SINGLE_SUCCESS
                                }

                                val abilityArg = StringArgument.getString(ctx, "ability")
                                val ability = FoundYou.abilityManager.getAbility(abilityArg)
                                if (ability == null) {
                                    host.sendSystemMessage(
                                        TextUtil.formatLangFor(
                                            host,
                                            "foundyou.command.room.settings.ability_not_found",
                                            FormattingUtil.unparsed("ability", abilityArg)
                                        )
                                    )
                                    return@executes Command.SINGLE_SUCCESS
                                }

                                room.settings.clearAbilityOverrides(ability.id)
                                host.sendSystemMessage(
                                    TextUtil.formatLangFor(
                                        host,
                                        "foundyou.command.room.settings.ability_reset",
                                        FormattingUtil.unparsed("ability", ability.id.path)
                                    )
                                )
                                Command.SINGLE_SUCCESS
                            }
                        }

                        argument("setting", StringArgument.word()) {
                            suggests(ABILITY_SETTINGS)

                            executes { ctx ->
                                val host = ctx.source.playerOrException
                                val room = RoomManager.getRoomByHost(host.uuid)
                                if (room == null) {
                                    host.sendSystemMessage(
                                        TextUtil.formatLangFor(host, "foundyou.command.room.not_host")
                                    )
                                    return@executes Command.SINGLE_SUCCESS
                                }

                                val abilityArg = StringArgument.getString(ctx, "ability")
                                val ability = FoundYou.abilityManager.getAbility(abilityArg)
                                if (ability == null) {
                                    host.sendSystemMessage(
                                        TextUtil.formatLangFor(
                                            host,
                                            "foundyou.command.room.settings.ability_not_found",
                                            FormattingUtil.unparsed("ability", abilityArg)
                                        )
                                    )
                                    return@executes Command.SINGLE_SUCCESS
                                }

                                val settingKey = FoundYouConfig.normalizeKey(StringArgument.getString(ctx, "setting"))
                                val primitive = ability.getConfigPrimitive(settingKey)
                                if (primitive == null) {
                                    host.sendSystemMessage(
                                        TextUtil.formatLangFor(
                                            host,
                                            "foundyou.command.room.settings.ability_setting_not_found",
                                            FormattingUtil.unparsed("ability", ability.id.path),
                                            FormattingUtil.unparsed("setting", settingKey)
                                        )
                                    )
                                    return@executes Command.SINGLE_SUCCESS
                                }

                                val currentValue = room.settings.getAbilityValue(ability.id, settingKey) ?: primitive.asString
                                host.sendSystemMessage(
                                    TextUtil.formatLangFor(
                                        host,
                                        "foundyou.command.room.settings.ability_value",
                                        FormattingUtil.unparsed("ability", ability.id.path),
                                        FormattingUtil.unparsed("setting", settingKey),
                                        FormattingUtil.unparsed("value", currentValue)
                                    )
                                )
                                Command.SINGLE_SUCCESS
                            }

                            argument("value", StringArgument.greedyString()) {
                                suggests(ABILITY_SETTING_VALUES)
                                executes { ctx ->
                                    val host = ctx.source.playerOrException
                                    val room = RoomManager.getRoomByHost(host.uuid)
                                    if (room == null) {
                                        host.sendSystemMessage(
                                            TextUtil.formatLangFor(host, "foundyou.command.room.not_host")
                                        )
                                        return@executes Command.SINGLE_SUCCESS
                                    }

                                    val abilityArg = StringArgument.getString(ctx, "ability")
                                    val ability = FoundYou.abilityManager.getAbility(abilityArg)
                                    if (ability == null) {
                                        host.sendSystemMessage(
                                            TextUtil.formatLangFor(
                                                host,
                                                "foundyou.command.room.settings.ability_not_found",
                                                FormattingUtil.unparsed("ability", abilityArg)
                                            )
                                        )
                                        return@executes Command.SINGLE_SUCCESS
                                    }

                                    val settingKey = FoundYouConfig.normalizeKey(StringArgument.getString(ctx, "setting"))
                                    val primitive = ability.getConfigPrimitive(settingKey)
                                    if (primitive == null) {
                                        host.sendSystemMessage(
                                            TextUtil.formatLangFor(
                                                host,
                                                "foundyou.command.room.settings.ability_setting_not_found",
                                                FormattingUtil.unparsed("ability", ability.id.path),
                                                FormattingUtil.unparsed("setting", settingKey)
                                            )
                                        )
                                        return@executes Command.SINGLE_SUCCESS
                                    }

                                    val rawValue = StringArgument.getString(ctx, "value").trim()
                                    if (rawValue.equals("default", ignoreCase = true)) {
                                        room.settings.clearAbilityOverride(ability.id, settingKey)
                                        host.sendSystemMessage(
                                            TextUtil.formatLangFor(
                                                host,
                                                "foundyou.command.room.settings.updated",
                                                FormattingUtil.unparsed("setting", "${ability.id.path}.$settingKey"),
                                                FormattingUtil.unparsed("value", primitive.asString)
                                            )
                                        )
                                        return@executes Command.SINGLE_SUCCESS
                                    }

                                    val parsed: Any? = when {
                                        primitive.isBoolean -> when {
                                            rawValue.equals("true", ignoreCase = true) -> true
                                            rawValue.equals("false", ignoreCase = true) -> false
                                            else -> null
                                        }
                                        primitive.isNumber -> {
                                            val d = rawValue.toDoubleOrNull()
                                            if (d == null || !d.isFinite()) null
                                            else if (!rawValue.contains('.') && d == d.toLong().toDouble()) d.toLong()
                                            else d
                                        }
                                        else -> rawValue
                                    }

                                    if (parsed == null) {
                                        val expectedType = when {
                                            primitive.isBoolean -> "true/false"
                                            primitive.isNumber -> "number"
                                            else -> "string"
                                        }
                                        host.sendSystemMessage(
                                            TextUtil.formatLangFor(
                                                host,
                                                "foundyou.command.room.settings.invalid_value",
                                                FormattingUtil.unparsed("value", rawValue),
                                                FormattingUtil.unparsed("expected", expectedType)
                                            )
                                        )
                                        return@executes Command.SINGLE_SUCCESS
                                    }

                                    room.settings.setAbilityOverride(ability.id, settingKey, parsed)
                                    host.sendSystemMessage(
                                        TextUtil.formatLangFor(
                                            host,
                                            "foundyou.command.room.settings.updated",
                                            FormattingUtil.unparsed("setting", "${ability.id.path}.$settingKey"),
                                            FormattingUtil.unparsed("value", parsed)
                                        )
                                    )
                                    Command.SINGLE_SUCCESS
                                }
                            }
                        }
                    }
                }

                literal("role") {
                    argument("role", StringArgument.word()) {
                        suggests(RoleArgument.SUGGESTIONS)

                        executes { ctx ->
                            val host = ctx.source.playerOrException
                            val room = RoomManager.getRoomByHost(host.uuid)
                            if (room == null) {
                                host.sendSystemMessage(
                                    TextUtil.formatLangFor(host, "foundyou.command.room.not_host")
                                )
                                return@executes Command.SINGLE_SUCCESS
                            }

                            val roleId = StringArgument.getString(ctx, "role")
                            val role = FoundYou.roleManager.getRole(roleId)
                            if (role == null) {
                                host.sendSystemMessage(
                                    TextUtil.formatLangFor(
                                        host,
                                        "foundyou.command.room.settings.role_not_found",
                                        FormattingUtil.unparsed("role", roleId)
                                    )
                                )
                                return@executes Command.SINGLE_SUCCESS
                            }

                            host.sendSystemMessage(
                                TextUtil.formatLangFor(
                                    host,
                                    "foundyou.command.room.settings.role_info",
                                    FormattingUtil.unparsed("role", role.id),
                                    FormattingUtil.unparsed("enabled", room.settings.isRoleEnabled(role.id)),
                                    FormattingUtil.unparsed("max_players", room.settings.getEffectiveMaxPlayers(role))
                                )
                            )
                            Command.SINGLE_SUCCESS
                        }

                        literal("enabled") {
                            argument("value", BooleanArgument.bool()) {
                                executes { ctx ->
                                    val host = ctx.source.playerOrException
                                    val room = RoomManager.getRoomByHost(host.uuid)
                                    if (room == null) {
                                        host.sendSystemMessage(
                                            TextUtil.formatLangFor(host, "foundyou.command.room.not_host")
                                        )
                                        return@executes Command.SINGLE_SUCCESS
                                    }

                                    val roleId = StringArgument.getString(ctx, "role")
                                    val role = FoundYou.roleManager.getRole(roleId)
                                    if (role == null) {
                                        host.sendSystemMessage(
                                            TextUtil.formatLangFor(
                                                host,
                                                "foundyou.command.room.settings.role_not_found",
                                                FormattingUtil.unparsed("role", roleId)
                                            )
                                        )
                                        return@executes Command.SINGLE_SUCCESS
                                    }

                                    val enabled = BooleanArgument.getBool(ctx, "value")
                                    room.settings.setRoleEnabled(role.id, enabled)
                                    host.sendSystemMessage(
                                        TextUtil.formatLangFor(
                                            host,
                                            "foundyou.command.room.settings.updated",
                                            FormattingUtil.unparsed("setting", "role.${role.id}.enabled"),
                                            FormattingUtil.unparsed("value", enabled)
                                        )
                                    )
                                    Command.SINGLE_SUCCESS
                                }
                            }
                        }

                        literal("max_players") {
                            argument("value", StringArgument.word()) {
                                suggests(ROLE_MAX_PLAYER_VALUES)
                                executes { ctx ->
                                    val host = ctx.source.playerOrException
                                    val room = RoomManager.getRoomByHost(host.uuid)
                                    if (room == null) {
                                        host.sendSystemMessage(
                                            TextUtil.formatLangFor(host, "foundyou.command.room.not_host")
                                        )
                                        return@executes Command.SINGLE_SUCCESS
                                    }

                                    val roleId = StringArgument.getString(ctx, "role")
                                    val role = FoundYou.roleManager.getRole(roleId)
                                    if (role == null) {
                                        host.sendSystemMessage(
                                            TextUtil.formatLangFor(
                                                host,
                                                "foundyou.command.room.settings.role_not_found",
                                                FormattingUtil.unparsed("role", roleId)
                                            )
                                        )
                                        return@executes Command.SINGLE_SUCCESS
                                    }

                                    val raw = StringArgument.getString(ctx, "value")
                                    if (raw.equals("default", ignoreCase = true)) {
                                        room.settings.clearRoleMaxPlayers(role.id)
                                        host.sendSystemMessage(
                                            TextUtil.formatLangFor(
                                                host,
                                                "foundyou.command.room.settings.updated",
                                                FormattingUtil.unparsed("setting", "role.${role.id}.max_players"),
                                                FormattingUtil.unparsed("value", role.maxPlayers)
                                            )
                                        )
                                        return@executes Command.SINGLE_SUCCESS
                                    }

                                    val maxPlayers = raw.toIntOrNull()
                                    if (maxPlayers == null || maxPlayers < -1) {
                                        host.sendSystemMessage(
                                            TextUtil.formatLangFor(
                                                host,
                                                "foundyou.command.room.settings.invalid_value",
                                                FormattingUtil.unparsed("value", raw),
                                                FormattingUtil.unparsed("expected", "integer >= -1 or 'default'")
                                            )
                                        )
                                        return@executes Command.SINGLE_SUCCESS
                                    }

                                    room.settings.setRoleMaxPlayers(role.id, maxPlayers)
                                    host.sendSystemMessage(
                                        TextUtil.formatLangFor(
                                            host,
                                            "foundyou.command.room.settings.updated",
                                            FormattingUtil.unparsed("setting", "role.${role.id}.max_players"),
                                            FormattingUtil.unparsed("value", maxPlayers)
                                        )
                                    )
                                    Command.SINGLE_SUCCESS
                                }
                            }
                        }

                        literal("reset") {
                            executes { ctx ->
                                val host = ctx.source.playerOrException
                                val room = RoomManager.getRoomByHost(host.uuid)
                                if (room == null) {
                                    host.sendSystemMessage(
                                        TextUtil.formatLangFor(host, "foundyou.command.room.not_host")
                                    )
                                    return@executes Command.SINGLE_SUCCESS
                                }

                                val roleId = StringArgument.getString(ctx, "role")
                                val role = FoundYou.roleManager.getRole(roleId)
                                if (role == null) {
                                    host.sendSystemMessage(
                                        TextUtil.formatLangFor(
                                            host,
                                            "foundyou.command.room.settings.role_not_found",
                                            FormattingUtil.unparsed("role", roleId)
                                        )
                                    )
                                    return@executes Command.SINGLE_SUCCESS
                                }

                                room.settings.resetRole(role.id)
                                host.sendSystemMessage(
                                    TextUtil.formatLangFor(
                                        host,
                                        "foundyou.command.room.settings.role_reset",
                                        FormattingUtil.unparsed("role", role.id)
                                    )
                                )
                                Command.SINGLE_SUCCESS
                            }
                        }
                    }
                }
            }

            literal("forceadd") {
                requiresPermission(PermissionLevel.GAMEMASTERS)
                argument("player", EntityArgument.players()) {
                    executes { ctx ->
                        val executor = ctx.source.playerOrException
                        val room = RoomManager.getRoomOf(executor)
                        if (room == null) {
                            executor.sendSystemMessage(
                                TextUtil.formatLangFor(executor, "foundyou.command.room.not_in_room")
                            )
                            return@executes Command.SINGLE_SUCCESS
                        }

                        val targets = EntityArgument.getPlayers(ctx, "player")
                        for (target in targets) {
                            if (room.hasPlayer(target)) {
                                executor.sendSystemMessage(
                                    TextUtil.formatLangFor(
                                        executor,
                                        "foundyou.command.room.target_already_in_room",
                                        FormattingUtil.unparsed("player", target.scoreboardName)
                                    )
                                )
                                continue
                            }
                            if (target.getMinigame() != null) {
                                executor.sendSystemMessage(
                                    TextUtil.formatLangFor(
                                        executor,
                                        "foundyou.command.room.target_in_minigame",
                                        FormattingUtil.unparsed("player", target.scoreboardName)
                                    )
                                )
                                continue
                            }

                            room.addPlayer(target)
                            ctx.source.server.commands.sendCommands(target)
                            target.sendSystemMessage(
                                TextUtil.formatLangFor(target, "foundyou.command.room.forceadded_self")
                            )
                            executor.sendSystemMessage(
                                TextUtil.formatLangFor(
                                    executor,
                                    "foundyou.command.room.forceadded_other",
                                    FormattingUtil.unparsed("player", target.scoreboardName)
                                )
                            )
                        }
                        Command.SINGLE_SUCCESS
                    }
                }
            }

            literal("join") {
                argument("player", StringArgument.word()) {
                    suggests(JOINABLE_HOSTS)
                    executes { ctx ->
                        val player = ctx.source.playerOrException
                        if (RoomManager.isHost(player) || player.getMinigame() != null) {
                            player.sendSystemMessage(
                                TextUtil.formatLangFor(player, "foundyou.command.room.already_in_minigame")
                            )
                            return@executes Command.SINGLE_SUCCESS
                        }

                        val hostName = StringArgument.getString(ctx, "player")
                        val room = RoomManager.getRoomByHostName(ctx.source.server, hostName)
                        if (room == null) {
                            player.sendSystemMessage(
                                TextUtil.formatLangFor(
                                    player,
                                    "foundyou.command.room.not_found",
                                    FormattingUtil.unparsed("host", hostName)
                                )
                            )
                            return@executes Command.SINGLE_SUCCESS
                        }

                        val invited = RoomManager.consumeInvite(player.uuid, room.id)
                        if (!room.settings.open && !invited) {
                            player.sendSystemMessage(
                                TextUtil.formatLangFor(
                                    player,
                                    "foundyou.command.room.not_open",
                                    FormattingUtil.unparsed("host", hostName)
                                )
                            )
                            return@executes Command.SINGLE_SUCCESS
                        }

                        room.addPlayer(player)
                        ctx.source.server.commands.sendCommands(player)
                        player.sendSystemMessage(
                            TextUtil.formatLangFor(
                                player,
                                "foundyou.command.room.joined",
                                FormattingUtil.unparsed("host", hostName)
                            )
                        )
                        ctx.source.server.playerList.getPlayer(room.hostUuid)?.let { host ->
                            host.sendSystemMessage(
                                TextUtil.formatLangFor(
                                    host,
                                    "foundyou.command.room.player_joined",
                                    FormattingUtil.unparsed("player", player.scoreboardName)
                                )
                            )
                        }
                        Command.SINGLE_SUCCESS
                    }
                }
            }
        }
    }
}
