package pro.fazeclan.river.foundyou.game

import net.casual.arcade.dimensions.utils.impl.VoidChunkGenerator
import net.casual.arcade.events.GlobalEventHandler
import net.casual.arcade.minigame.Minigame
import net.casual.arcade.minigame.annotation.Listener
import net.casual.arcade.minigame.data.MinigameDataSet
import net.casual.arcade.minigame.data.impl.MinigameWorldData
import net.casual.arcade.minigame.events.MinigameCloseEvent
import net.casual.arcade.minigame.events.MinigameInitializeEvent
import net.casual.arcade.minigame.events.MinigameRemovePlayerEvent
import net.casual.arcade.minigame.events.MinigameSetPlayingEvent
import net.casual.arcade.minigame.managers.MinigameLevelManager
import net.casual.arcade.nametags.Nametag
import net.casual.arcade.observer.Observer
import net.casual.arcade.observer.PlayerObserver
import net.casual.arcade.utils.TimeUtils.Seconds
import net.casual.arcade.utils.TimeUtils.Ticks
import net.casual.arcade.utils.coroutine.delay
import net.casual.arcade.utils.entity.teleportTo
import net.casual.arcade.utils.level.set
import net.casual.arcade.utils.math.location.LocationWithLevel
import net.casual.arcade.utils.player.sendTitle
import net.casual.arcade.virtual.visuals.tab.VanillaPlayerListEntries
import net.casual.arcade.virtual.visuals.tab.VirtualPlayerList
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.EquipmentSlotGroup
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.item.component.ItemAttributeModifiers
import net.minecraft.world.level.dimension.BuiltinDimensionTypes
import net.minecraft.world.level.gamerules.GameRules
import net.minecraft.world.scores.PlayerTeam
import net.minecraft.world.scores.Team
import net.minecraft.world.scores.TeamColor
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.condition.HudManager
import pro.fazeclan.river.foundyou.condition.TimedHudCondition
import pro.fazeclan.river.foundyou.event.GamePlayerLoseEvent
import pro.fazeclan.river.foundyou.event.GamePlayerWinEvent
import pro.fazeclan.river.foundyou.event.GracePeriodOverEvent
import pro.fazeclan.river.foundyou.listener.AbilityListeners
import pro.fazeclan.river.foundyou.listener.AchievementListeners
import pro.fazeclan.river.foundyou.listener.GameListeners
import pro.fazeclan.river.foundyou.listener.StatisticListeners
import pro.fazeclan.river.foundyou.module.FoundYouMapData
import pro.fazeclan.river.foundyou.role.Faction
import pro.fazeclan.river.foundyou.role.Role
import pro.fazeclan.river.foundyou.room.RoomSettings
import pro.fazeclan.river.foundyou.util.FormattingUtil
import pro.fazeclan.river.foundyou.util.GameFunctions
import pro.fazeclan.river.foundyou.util.RoleUtil
import pro.fazeclan.river.foundyou.util.TimeUtil
import java.util.Optional
import java.util.UUID
import java.util.concurrent.ThreadLocalRandom

class FoundYouGame(
    server: MinecraftServer,
    uuid: UUID,
    val data: MinigameDataSet,
    val roomSettings: RoomSettings = RoomSettings()
) : Minigame(server, uuid, ID, FoundYouPhase.entries) {

    val mapData: FoundYouMapData = this.data.require(FoundYouMapData.type)

    val level: ServerLevel get() = this.levels.require(ID)

    val values: GameValues = GameValues()

    val hud: HudManager = HudManager()

    private lateinit var huntersTeam: PlayerTeam
    private lateinit var runnersTeam: PlayerTeam

    fun runnerSpawn(): LocationWithLevel<ServerLevel> = mapData.spawn.with(this.level)

    fun hunterSpawn(): LocationWithLevel<ServerLevel> = mapData.hunterSpawn.with(this.level)

    @Listener
    private fun handleSetPlaying(event: MinigameSetPlayingEvent) {
        event.player.teleportTo(runnerSpawn())
    }

    @Listener
    private fun init(event: MinigameInitializeEvent) {
        this.initLevel()
        this.initPhases()
        this.initTeams()
        this.initNametags()
        this.initTabList()

        this.levels.spawn = MinigameLevelManager.SpawnLocation.global(runnerSpawn())

        GameListeners.register(this)
        AbilityListeners.register(this)
        StatisticListeners.register(this)
        AchievementListeners.register(this)
        FoundYou.abilityManager.registerEvents(this)

        this.settings.tickFreezeOnPause.set(true)
        this.settings.canGetHungry.set(false)
        this.settings.canPvp.set(true)
        this.settings.canDropItems.set(false)
        this.settings.isChatGlobal.set(true)
        this.settings.canCrossChat = false
        this.levels.setGameRules {
            set(GameRules.KEEP_INVENTORY, true)
            set(GameRules.SPAWN_MOBS, false)
            set(GameRules.RANDOM_TICK_SPEED, 0)
            set(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0)
            set(GameRules.ADVANCE_TIME, false)
            set(GameRules.ADVANCE_WEATHER, false)
            set(GameRules.LOCATOR_BAR, false)
            set(GameRules.REDUCED_DEBUG_INFO, true)
            set(GameRules.FALL_DAMAGE, false)
            set(GameRules.COMMAND_BLOCKS_WORK, true)
            set(GameRules.COMMAND_BLOCK_OUTPUT, false)
        }
    }

    private fun initLevel() {
        this.levels.create(ID) {
            randomDimensionKey()
            spoofedDimensionKey(mapData.id)
            dimensionType(BuiltinDimensionTypes.OVERWORLD)
            chunkGenerator(VoidChunkGenerator(server))
        }

        this.data.require(MinigameWorldData.type).extract(this.server, this.level.dimension())
    }

    private fun initPhases() {
        this.phases.coroutines[FoundYouPhase.GRACE] = this::graceLogic
        this.phases.coroutines[FoundYouPhase.PLAYING] = this::playingLogic
        this.phases.coroutines[FoundYouPhase.ENDING] = this::endingLogic
        this.phases.coroutines[FoundYouPhase.FINISH] = this::finishLogic
    }

    private fun initTeams() {
        val suffix = this.uuid.toString().substring(0, 8)
        val scoreboard = this.server.scoreboard
        this.huntersTeam = (scoreboard.getPlayerTeam("fy_h_$suffix") ?: scoreboard.addPlayerTeam("fy_h_$suffix")).apply {
            displayName = FormattingUtil.translate("foundyou.game.team.hunter")
            color = Optional.of(TeamColor.RED)
            nameTagVisibility = Team.Visibility.NEVER
            collisionRule = Team.CollisionRule.NEVER
        }
        this.runnersTeam = (scoreboard.getPlayerTeam("fy_r_$suffix") ?: scoreboard.addPlayerTeam("fy_r_$suffix")).apply {
            displayName = FormattingUtil.translate("foundyou.game.team.runner")
            color = Optional.of(TeamColor.GREEN)
            nameTagVisibility = Team.Visibility.NEVER
            collisionRule = Team.CollisionRule.NEVER
        }

        this.scopes.root.register<MinigameRemovePlayerEvent> { event ->
            this.removeFromFactionTeam(event.player)
        }

        this.scopes.root.register<MinigameCloseEvent> {
            val sb = this.server.scoreboard
            if (this::huntersTeam.isInitialized) {
                sb.removePlayerTeam(this.huntersTeam)
            }
            if (this::runnersTeam.isInitialized) {
                sb.removePlayerTeam(this.runnersTeam)
            }
        }
    }

    fun addToFactionTeam(player: ServerPlayer, faction: Faction) {
        val team = if (faction == Faction.HUNTERS) this.huntersTeam else this.runnersTeam
        this.server.scoreboard.addPlayerToTeam(player.scoreboardName, team)
    }

    fun removeFromFactionTeam(player: ServerPlayer) {
        val team = player.team
        if (team === this.huntersTeam || team === this.runnersTeam) {
            this.server.scoreboard.removePlayerFromTeam(player.scoreboardName, team)
        }
    }

    private fun initNametags() {
        this.visuals.addNametag(object : Nametag {
            override fun getComponent(observee: Entity): Component {
                val target = observee as? ServerPlayer ?: return Component.empty()
                val faction = RoleUtil.getFaction(target, values) ?: return Component.empty()
                return if (faction == Faction.HUNTERS) {
                    FormattingUtil.translate("foundyou.game.nametag.hunter", FormattingUtil.unparsed("player", target.scoreboardName))
                } else {
                    FormattingUtil.translate("foundyou.game.nametag.runner", FormattingUtil.unparsed("player", target.scoreboardName))
                }
            }

            override fun isObservable(observee: Entity, observer: Observer): Boolean {
                val target = observee as? ServerPlayer ?: return false
                val viewer = (observer as? PlayerObserver)?.player ?: return false
                return RoleUtil.getFaction(target, values) != null && (RoleUtil.isSameFaction(viewer, target, values) ||
                        RoleUtil.getFaction(viewer, values) == Faction.RUNNERS)
            }
        })
    }

    private fun initTabList() {
        val playerList = VirtualPlayerList(
            this.server,
            VanillaPlayerListEntries(supplier = { this.players.all.toList() })
        )
        playerList.header.set(FormattingUtil.translate("foundyou.game.tablist.header"))
        this.visuals.setPlayerListDisplay(playerList)
    }

    private suspend fun graceLogic() {
        val playing = this.players.playing.toList()
        if (playing.isEmpty()) return

        val hunterCount = this.roomSettings.resolveHunterCount(playing.size)
        val runners = playing.shuffled().toMutableList()
        val hunters = ArrayList<ServerPlayer>()

        repeat(hunterCount) {
            if (runners.isNotEmpty()) {
                hunters.add(runners.removeFirst())
            }
        }

        assignRoles(hunters, Faction.HUNTERS, hunterSpawn())
        assignRoles(runners, Faction.RUNNERS, runnerSpawn())

        for (player in playing) {
            val role = RoleUtil.getRole(player, values) ?: continue
            this.stats.getOrCreateStat(player, FoundYouStats.GAMES_PLAYED).modify { it + 1 }

            if (role.faction == Faction.HUNTERS) {
                this.stats.getOrCreateStat(player, FoundYouStats.GAMES_PLAYED_AS_HUNTER).modify { it + 1 }

                if (hunterCount == 1) {
                    val boots = player.getItemBySlot(EquipmentSlot.FEET)
                    if (!boots.isEmpty) {
                        val existing = boots.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                        val updated = existing.withModifierAdded(
                            Attributes.MAX_HEALTH,
                            AttributeModifier(
                                FoundYou.id("max_health"),
                                10.0,
                                AttributeModifier.Operation.ADD_VALUE
                            ),
                            EquipmentSlotGroup.FEET
                        )
                        boots.set(DataComponents.ATTRIBUTE_MODIFIERS, updated)
                    }
                }
            } else {
                this.stats.getOrCreateStat(player, FoundYouStats.GAMES_PLAYED_AS_RUNNER).modify { it + 1 }
            }
        }

        val graceLength = values.setValue("grace_length", mapData.graceLength)
        val gameLength = values.setValue("game_length", mapData.initialTime)
        values.setValue("max_game_length", mapData.maxGameLength)
        values.setValue("tick", 0L)

        val timedCondition = hud.getOrCreateWorld("game_${this.uuid}") {
            TimedHudCondition(
                hudProvider = { tc ->
                    val currentLength = values.getValue("game_length", gameLength)
                    if (tc.duration >= currentLength) {
                        val remainingGrace = tc.duration - currentLength
                        "<gold><b>${TimeUtil.ticksIntoReadableFormat(remainingGrace)}</b></gold>"
                    } else {
                        "<red><b>${TimeUtil.ticksIntoReadableFormat(tc.duration)}</b></red>"
                    }
                },
                priority = 10
            )
        }
        timedCondition.duration = gameLength + graceLength

        while (!this.closed) {
            val allPlayers = this.players.all.toList()
            val tick = values.setValue("tick", values.getValue("tick", 0L) + 1L)

            if (!areRunnersAlive(allPlayers) || !areHuntersAlive(allPlayers)) {
                return
            }

            if (tick == 100L) {
                val title = FormattingUtil.parse(mapData.name)
                val subtitle = FormattingUtil.parse(mapData.credits)
                for (player in allPlayers) {
                    player.sendTitle(title, subtitle)
                }
            }

            hud.tickAndRender(allPlayers)

            if (tick >= graceLength) {
                val spawn = runnerSpawn()
                for (player in allPlayers) {
                    player.sendSystemMessage(FormattingUtil.translateFor(player, "foundyou.game.grace_over"))
                    if (RoleUtil.getFaction(player, values) == Faction.HUNTERS) {
                        player.teleportTo(spawn)
                        player.addEffect(
                            MobEffectInstance(
                                MobEffects.GLOWING,
                                MobEffectInstance.INFINITE_DURATION,
                                0,
                                true,
                                false,
                                true
                            )
                        )
                    }
                }

                GlobalEventHandler.Server.broadcast(GracePeriodOverEvent(this, this.level, allPlayers))
                return
            }

            delay(1.Ticks)
        }
    }

    private suspend fun playingLogic() {
        while (!this.closed) {
            val allPlayers = this.players.all.toList()

            if (!areRunnersAlive(allPlayers) || !areHuntersAlive(allPlayers)) {
                return
            }

            val graceLength = values.getValue("grace_length", 100L)
            val gameLength = values.getValue("game_length", 100L)
            val totalGameLength = graceLength + gameLength

            val tick = values.setValue("tick", values.getValue("tick", 0L) + 1L)

            if (tick == totalGameLength - 200L) {
                for (player in allPlayers) {
                    player.addEffect(
                        MobEffectInstance(
                            MobEffects.GLOWING,
                            200,
                            0,
                            true,
                            false,
                            true
                        )
                    )
                    player.sendSystemMessage(FormattingUtil.translateFor(player, "foundyou.game.final_stretch"))
                }
            }

            hud.tickAndRender(allPlayers)

            if (tick >= totalGameLength) {
                return
            }

            delay(1.Ticks)
        }
    }

    private suspend fun endingLogic() {
        this.settings.canPvp.set(false)

        val allPlayers = this.players.all.toList()
        val runnersWon = areRunnersAlive(allPlayers)

        hud.removeWorld("game_${this.uuid}")

        val winnerKey = if (runnersWon) "foundyou.game.win.runners" else "foundyou.game.win.hunters"

        for (player in allPlayers) {
            FoundYou.voicechat?.removePlayer(player)

            player.sendTitle(
                FormattingUtil.translateFor(player, winnerKey),
                FormattingUtil.translateFor(player, "foundyou.game.win.subtitle")
            )

            val faction = RoleUtil.getFaction(player, values)
            if (runnersWon) {
                if (faction == Faction.RUNNERS) {
                    GlobalEventHandler.Server.broadcast(GamePlayerWinEvent(this, player, Faction.RUNNERS))
                } else if (faction == Faction.HUNTERS) {
                    GlobalEventHandler.Server.broadcast(GamePlayerLoseEvent(this, player, Faction.HUNTERS))
                }
            } else {
                if (faction == Faction.HUNTERS) {
                    GlobalEventHandler.Server.broadcast(GamePlayerWinEvent(this, player, Faction.HUNTERS))
                } else if (faction == Faction.RUNNERS) {
                    GlobalEventHandler.Server.broadcast(GamePlayerLoseEvent(this, player, Faction.RUNNERS))
                }
            }

            GameFunctions.removePlayer(this, player)
            player.setGlowingTag(false)
        }

        delay(5.Seconds)
    }

    private suspend fun finishLogic() {
        hud.clear()
        values.clear()
        FoundYou.voicechat?.clearGame(this.uuid)
        this.close()
    }

    fun isFactionAlive(players: List<ServerPlayer>, faction: Faction): Boolean {
        return players.any { player ->
            RoleUtil.isAlive(player) && faction == RoleUtil.getFaction(player, values)
        }
    }

    fun areRunnersAlive(players: List<ServerPlayer>): Boolean = isFactionAlive(players, Faction.RUNNERS)

    fun areHuntersAlive(players: List<ServerPlayer>): Boolean = isFactionAlive(players, Faction.HUNTERS)

    private fun assignRoles(
        players: List<ServerPlayer>,
        faction: Faction,
        location: LocationWithLevel<ServerLevel>
    ) {
        val manager = FoundYou.roleManager

        val enabledRoles = manager.getRoles(faction).filter { this.roomSettings.isRoleEnabled(it.id) }

        val limitedRoles = ArrayList<Role>()
        val unlimitedRoles = ArrayList<Role>()
        for (role in enabledRoles) {
            val maxPlayers = this.roomSettings.getEffectiveMaxPlayers(role)
            if (maxPlayers > -1) {
                repeat(maxPlayers) {
                    limitedRoles.add(role)
                }
            } else {
                unlimitedRoles.add(role)
            }
        }
        limitedRoles.shuffle()
        unlimitedRoles.shuffle()

        val size = unlimitedRoles.size
        var index = 0

        val dividend = this.roomSettings.effectiveRoleChanceDividend().toFloat()
        var chance = 1.0f

        for (player in players) {
            if (chance > 0f) {
                if (ThreadLocalRandom.current().nextFloat() <= chance && limitedRoles.isNotEmpty()) {
                    GameFunctions.addPlayer(this, player, limitedRoles.removeFirst(), location)
                    chance /= dividend
                    continue
                }
                chance = 0f
            }

            if (size == 0) {
                if (limitedRoles.isNotEmpty()) {
                    GameFunctions.addPlayer(this, player, limitedRoles.removeFirst(), location)
                }
                continue
            }
            if (index >= size) {
                index = 0
            }

            GameFunctions.addPlayer(this, player, unlimitedRoles[index], location)
            index++
        }
    }

    companion object {
        val ID: Identifier = FoundYou.id("game")
    }
}
