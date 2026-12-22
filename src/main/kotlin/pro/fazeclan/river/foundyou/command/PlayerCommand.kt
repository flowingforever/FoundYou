package pro.fazeclan.river.foundyou.command

import com.mojang.brigadier.Command
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.casual.arcade.commands.CommandTree
import net.casual.arcade.commands.utils.argument
import net.casual.arcade.commands.utils.literal
import net.casual.arcade.commands.utils.requiresPermission
import net.casual.arcade.utils.math.location.Location
import net.casual.arcade.utils.math.location.LocationWithLevel
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.arguments.EntityArgument
import net.minecraft.commands.arguments.StringArgument
import net.minecraft.server.permissions.Permission
import net.minecraft.server.permissions.PermissionLevel
import net.minecraft.world.level.GameType
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.command.arguments.RoleArgument
import pro.fazeclan.river.foundyou.role.Faction
import pro.fazeclan.river.foundyou.util.FormattingUtil
import pro.fazeclan.river.foundyou.util.GameFunctions
import pro.fazeclan.river.foundyou.util.RoleUtil
import pro.fazeclan.river.foundyou.util.TextUtil

object PlayerCommand {

    fun command(): LiteralArgumentBuilder<CommandSourceStack> {
        return CommandTree.buildLiteral("player") {
            requiresPermission(PermissionLevel.GAMEMASTERS)

            literal("add") {
                argument("game_player", EntityArgument.player()) {
                    argument("players", EntityArgument.players()) {
                        argument("role", StringArgument.word()) {
                            suggests(RoleArgument.SUGGESTIONS)
                            executes { ctx ->
                                val source = ctx.source
                                val gamePlayer = EntityArgument.getPlayer(ctx, "game_player")
                                val game = RoleUtil.getGame(gamePlayer)
                                if (game == null) {
                                    source.sendSystemMessage(
                                        TextUtil.formatLangFor(source.player, "foundyou.command.player.not_in_game")
                                    )
                                    return@executes Command.SINGLE_SUCCESS
                                }

                                val role = RoleArgument.resolve(ctx, "role")
                                val players = EntityArgument.getPlayers(ctx, "players")
                                val location = LocationWithLevel(
                                    Location(gamePlayer.x, gamePlayer.y, gamePlayer.z, gamePlayer.yRot, gamePlayer.xRot),
                                    game.level
                                )

                                for (player in players) {
                                    if (!game.players.has(player)) {
                                        game.players.add(player)
                                    }
                                    GameFunctions.addPlayer(game, player, role, location)
                                    player.sendSystemMessage(
                                        TextUtil.formatLangFor(player, "foundyou.command.player.added_self")
                                    )
                                    source.sendSystemMessage(
                                        TextUtil.formatLangFor(source.player, "foundyou.command.player.added_other", FormattingUtil.unparsed("player", player.scoreboardName))
                                    )
                                }

                                Command.SINGLE_SUCCESS
                            }
                        }

                        executes { ctx ->
                            val source = ctx.source
                            val gamePlayer = EntityArgument.getPlayer(ctx, "game_player")
                            val game = RoleUtil.getGame(gamePlayer)
                            if (game == null) {
                                source.sendSystemMessage(
                                    TextUtil.formatLangFor(source.player, "foundyou.command.player.not_in_game")
                                )
                                return@executes Command.SINGLE_SUCCESS
                            }

                            val role = FoundYou.roleManager.getRandomUnlimitedRole(Faction.RUNNERS)
                            if (role == null) {
                                source.sendSystemMessage(
                                    TextUtil.formatLangFor(source.player, "foundyou.command.player.no_unlimited_runners")
                                )
                                return@executes Command.SINGLE_SUCCESS
                            }

                            val players = EntityArgument.getPlayers(ctx, "players")
                            val location = LocationWithLevel(
                                Location(gamePlayer.x, gamePlayer.y, gamePlayer.z, gamePlayer.yRot, gamePlayer.xRot),
                                game.level
                            )

                            for (player in players) {
                                if (!game.players.has(player)) {
                                    game.players.add(player)
                                }
                                GameFunctions.addPlayer(game, player, role, location)
                                player.sendSystemMessage(
                                    TextUtil.formatLangFor(player, "foundyou.command.player.added_self")
                                )
                                source.sendSystemMessage(
                                    TextUtil.formatLangFor(source.player, "foundyou.command.player.added_other", FormattingUtil.unparsed("player", player.scoreboardName))
                                )
                            }

                            Command.SINGLE_SUCCESS
                        }
                    }
                }
            }

            literal("remove") {
                argument("players", EntityArgument.players()) {
                    executes { ctx ->
                        val source = ctx.source
                        val players = EntityArgument.getPlayers(ctx, "players")

                        for (player in players) {
                            val game = RoleUtil.getGame(player)
                            if (game != null) {
                                GameFunctions.removePlayer(game, player)
                                game.players.remove(player)
                            }
                            RoleUtil.resetPlayer(player, GameType.ADVENTURE)
                            player.sendSystemMessage(
                                TextUtil.formatLangFor(player, "foundyou.command.player.removed_self")
                            )
                            source.sendSystemMessage(
                                TextUtil.formatLangFor(source.player, "foundyou.command.player.removed_other", FormattingUtil.unparsed("player", player.scoreboardName))
                            )
                        }

                        Command.SINGLE_SUCCESS
                    }
                }
            }
        }
    }
}
