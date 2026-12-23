package pro.fazeclan.river.foundyou.game.decision

import kotlinx.coroutines.awaitCancellation
import net.casual.arcade.dimensions.utils.impl.VoidChunkGenerator
import net.casual.arcade.events.server.ServerTickEvent
import net.casual.arcade.events.server.player.PlayerTickEvent
import net.casual.arcade.events.server.player.PlayerVoidDamageEvent
import net.casual.arcade.events.utils.await
import net.casual.arcade.minigame.Minigame
import net.casual.arcade.minigame.annotation.Listener
import net.casual.arcade.minigame.events.MinigameAddNewPlayerEvent
import net.casual.arcade.minigame.events.MinigameAddPlayerEvent
import net.casual.arcade.minigame.events.MinigameCloseEvent
import net.casual.arcade.minigame.events.MinigameInitializeEvent
import net.casual.arcade.minigame.events.MinigameRemovePlayerEvent
import net.casual.arcade.minigame.managers.MinigameLevelManager
import net.casual.arcade.scheduler.GlobalTickedScheduler
import net.casual.arcade.utils.TimeUtils.Seconds
import net.casual.arcade.utils.entity.teleportTo
import net.casual.arcade.utils.level.resetToDefault
import net.casual.arcade.utils.level.set
import net.casual.arcade.utils.math.location.Location
import net.casual.arcade.utils.math.location.LocationWithLevel
import net.casual.arcade.utils.player.clearPlayerInventory
import net.casual.arcade.utils.player.resetExperience
import net.casual.arcade.utils.player.resetHealth
import net.casual.arcade.utils.player.resetHunger
import net.casual.arcade.utils.player.sendActionBarMessage
import net.casual.arcade.virtual.visuals.tab.VanillaPlayerListEntries
import net.casual.arcade.virtual.visuals.tab.VirtualPlayerList
import net.minecraft.core.BlockPos
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.dimension.BuiltinDimensionTypes
import net.minecraft.world.level.gamerules.GameRules
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.game.FoundYouMinigameFactory
import pro.fazeclan.river.foundyou.game.decision.command.FoundYouDecisionReadyCommand
import pro.fazeclan.river.foundyou.game.decision.command.FoundYouDecisionVoteCommand
import pro.fazeclan.river.foundyou.game.decision.hud.FoundYouDecisionCountdown
import pro.fazeclan.river.foundyou.game.decision.vote.FoundYouMapVote
import pro.fazeclan.river.foundyou.module.FoundYouModules
import pro.fazeclan.river.foundyou.room.RoomSettings
import pro.fazeclan.river.foundyou.util.FormattingUtil
import java.util.UUID

class FoundYouDecisionMinigame(
    server: MinecraftServer,
    uuid: UUID
) : Minigame(server, uuid, ID, FoundYouDecisionPhase.entries) {

    var activeGame: FoundYouGame? = null
        private set

    val roomSettings: RoomSettings = RoomSettings()

    val level: ServerLevel get() = this.levels.require(ID)

    val votes: FoundYouMapVote = FoundYouMapVote()
    val countdown: FoundYouDecisionCountdown = FoundYouDecisionCountdown(this)

    fun ready(player: ServerPlayer, ready: Boolean): Boolean {
        val changed = when {
            ready -> this.tags.add(player, READY)
            else -> this.tags.remove(player, READY)
        }
        this.checkAllReady()
        return changed
    }

    fun readyCount(): Int = this.tags.getUUIDsFor(READY).size

    fun ready(player: ServerPlayer): Boolean = this.tags.has(player, READY)

    fun clearReadyPlayers() {
        this.tags.clear(READY)
    }

    private fun checkAllReady() {
        if (!this.state.isAt(FoundYouDecisionPhase.STARTING)) return
        val playing = this.players.playing
        if (playing.size >= MIN_PLAYERS && playing.all(this::ready)) {
            this.phases.set(FoundYouDecisionPhase.PLAYING)
        }
    }

    fun spawn(player: ServerPlayer): LocationWithLevel<ServerLevel>? = this.levels.spawn.get(player)

    fun teleport(player: ServerPlayer) {
        spawn(player)?.let { player.teleportTo(it) }
    }

    private fun initFoundYouGame(game: FoundYouGame) {
        game.scopes.root.register<MinigameCloseEvent> { this.returnToDecision(game) }

        var emptyTicks = 0
        game.scopes.root.register<ServerTickEvent> {
            if (game.players.onlinePlayerCount == 0) {
                emptyTicks++
                if (emptyTicks > 10.Seconds.ticks) {
                    game.close()
                }
            } else {
                emptyTicks = 0
            }
        }
    }

    private fun returnToDecision(game: FoundYouGame) {
        if (this.closed) return
        if (this.activeGame === game) {
            this.activeGame = null
            this.phases.set(FoundYouDecisionPhase.WAITING)
        }
        game.players.transferTo(this)
    }

    private fun createFoundYouGame(): FoundYouGame? {
        if (this.players.onlinePlayerCount < MIN_PLAYERS) return null

        val votedId = this.votes.selected(this.level.random)
        val mapId = votedId ?: FoundYouModules.ids().let { ids ->
            if (ids.isEmpty()) FoundYouMinigameFactory.DEFAULT_MAP
            else ids.elementAt(this.level.random.nextInt(ids.size))
        }
        val module = FoundYouModules.get(mapId)
            ?: FoundYouModules.get(FoundYouMinigameFactory.DEFAULT_MAP)
            ?: FoundYouModules.ids().firstOrNull()?.let { FoundYouModules.get(it) }
            ?: return null

        return FoundYouGame(this.server, UUID.randomUUID(), module, this.roomSettings.copy())
    }

    @Listener
    private fun init(event: MinigameInitializeEvent) {
        this.initLevel()
        this.initPhases()
        this.initTabList()

        this.levels.spawn = MinigameLevelManager.SpawnLocation.global(
            LocationWithLevel(
                Location(0.0, 11.0, 0.0, 0f, 0f),
                this.level
            )
        )

        this.commands.register(FoundYouDecisionVoteCommand(this))
        this.commands.register(FoundYouDecisionReadyCommand(this))

        this.settings.pauseOnServerStop = false
        this.settings.canPvp.set(false)
        this.settings.canGetHungry.set(false)
        this.settings.canTakeDamage.set(false)
        this.settings.canBreakBlocks.set(false)
        this.settings.canPlaceBlocks.set(false)
        this.settings.canDropItems.set(false)
        this.settings.canPickupItems.set(false)
        this.settings.canInteractAll = false
        this.settings.canCrossChat = true
    }

    @Listener
    private fun handleAddNewPlayer(event: MinigameAddNewPlayerEvent) {
        val player = event.player
        player.resetHealth()
        player.resetHunger()
        player.resetExperience()
        player.removeAllEffects()
        teleport(player)
    }

    @Listener
    private fun handleAddPlayer(event: MinigameAddPlayerEvent) {
        val player = event.player

        val game = this.activeGame
        if (game != null) {
            GlobalTickedScheduler.Server.later {
                game.players.add(player)
            }
            return
        }

        player.clearPlayerInventory()
        player.clearTitle()

        if (!this.players.isAdmin(player)) {
            player.setGameMode(GameType.ADVENTURE)
        }
    }

    @Listener
    private fun handleRemovePlayer(event: MinigameRemovePlayerEvent) {
        this.votes.rescind(event.player)

        if (this.state.isAt(FoundYouDecisionPhase.PLAYING)) return

        val remaining = this.players.all.count { it != event.player }
        if (remaining < MIN_PLAYERS) {
            this.phases.set(FoundYouDecisionPhase.WAITING)
            return
        }

        this.checkAllReady()
    }

    @Listener
    private fun handleVoidDamage(event: PlayerVoidDamageEvent) {
        teleport(event.player)
        event.cancel()
    }

    @Listener
    private fun handlePlayerTick(event: PlayerTickEvent) {
        val player = event.player
        val isReady = ready(player)
        val icon = if (isReady) "✔" else "❌"
        val key = if (isReady) "foundyou.voting.ready" else "foundyou.voting.not_ready"
        player.sendActionBarMessage(
            FormattingUtil.translateFor(player, key, FormattingUtil.unparsed("icon", icon))
        )
    }

    private fun initLevel() {
        val level = this.levels.create(ID) {
            randomDimensionKey()
            dimensionType(BuiltinDimensionTypes.OVERWORLD)
            chunkGenerator(VoidChunkGenerator(server))
            defaultLevelProperties()
            viewDistance(16)
            gameRules {
                resetToDefault()
                set(GameRules.KEEP_INVENTORY, true)
                set(GameRules.SPAWN_MOBS, false)
                set(GameRules.MOB_DROPS, false)
                set(GameRules.BLOCK_DROPS, false)
                set(GameRules.ENTITY_DROPS, false)
                set(GameRules.FALL_DAMAGE, false)
                set(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0)
                set(GameRules.RANDOM_TICK_SPEED, 0)
                set(GameRules.ADVANCE_WEATHER, false)
                set(GameRules.LOCATOR_BAR, false)
            }
            clockState(paused = true, totalTicks = 6000)
        }

        for (x in -5..4) {
            for (z in -5..4) {
                level.setBlock(
                    BlockPos(x, 10, z),
                    Blocks.GRASS_BLOCK.defaultBlockState(),
                    Block.UPDATE_ALL
                )
            }
        }

        level.worldBorder.size = 10.0
    }

    private fun initPhases() {
        this.phases.coroutines[FoundYouDecisionPhase.WAITING] = this::waitingLogic
        this.phases.coroutines[FoundYouDecisionPhase.STARTING] = this::startingLogic
        this.phases.coroutines[FoundYouDecisionPhase.PLAYING] = this::playingLogic
    }

    private fun initTabList() {
        val playerList = VirtualPlayerList(
            this.server,
            VanillaPlayerListEntries(supplier = { this.players.all.toList() })
        )
        playerList.header.set(FormattingUtil.translate("foundyou.game.tablist.header"))
        this.visuals.setPlayerListDisplay(playerList)
    }

    private suspend fun waitingLogic() {
        this.votes.clear()
        this.clearReadyPlayers()

        while (this.players.onlinePlayerCount < MIN_PLAYERS) {
            this.events.await<MinigameAddPlayerEvent>()
        }
    }

    private suspend fun startingLogic() {
        try {
            this.countdown.transition(duration = 60.Seconds, players = this.players::all)
        } finally {
            this.countdown.afterTransition(this.players.all)
        }
    }

    private suspend fun playingLogic() {
        val game = this.createFoundYouGame()
        if (game == null) {
            this.phases.set(FoundYouDecisionPhase.WAITING)
            return
        }

        this.initFoundYouGame(game)

        this.activeGame = game
        this.players.transferTo(game)
        game.start()

        awaitCancellation()
    }

    companion object {
        val ID: Identifier = FoundYou.id("decision")
        private val READY: Identifier = FoundYou.id("ready")
        private const val MIN_PLAYERS: Int = 2
    }
}
