package pro.fazeclan.river.foundyou.room

import net.minecraft.server.level.ServerPlayer
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.game.decision.FoundYouDecisionMinigame
import pro.fazeclan.river.foundyou.util.GameFunctions
import java.util.UUID

class Room(
    val decision: FoundYouDecisionMinigame,
    @Volatile var hostUuid: UUID
) {
    val id: UUID get() = decision.uuid

    val settings: RoomSettings get() = decision.roomSettings

    fun activeGame(): FoundYouGame? = decision.activeGame

    fun hasPlayer(player: ServerPlayer): Boolean {
        return decision.players.has(player) || activeGame()?.players?.has(player) == true
    }

    fun allPlayers(): List<ServerPlayer> {
        val result = LinkedHashSet<ServerPlayer>()
        result.addAll(decision.players.all)
        activeGame()?.let { result.addAll(it.players.all) }
        return result.toList()
    }

    fun isEmpty(): Boolean {
        return decision.players.onlinePlayerCount == 0 && (activeGame()?.players?.onlinePlayerCount ?: 0) == 0
    }

    fun addPlayer(player: ServerPlayer) {
        decision.players.add(player)
    }

    fun kickPlayer(player: ServerPlayer): Boolean {
        var removed = false
        val game = activeGame()
        if (game != null && game.players.has(player)) {
            GameFunctions.removePlayer(game, player)
            game.players.remove(player)
            removed = true
        }
        if (decision.players.has(player)) {
            decision.players.remove(player)
            removed = true
        }
        return removed
    }
}
