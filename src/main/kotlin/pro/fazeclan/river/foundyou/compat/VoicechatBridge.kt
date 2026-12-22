package pro.fazeclan.river.foundyou.compat

import net.minecraft.server.level.ServerPlayer
import pro.fazeclan.river.foundyou.game.FoundYouGame
import java.util.UUID

/**
 * Abstraction for Simple Voice Chat integration without actually importing the mod.
 */
interface VoicechatBridge {
    fun addHunter(game: FoundYouGame, player: ServerPlayer)
    fun addSpectator(game: FoundYouGame, player: ServerPlayer)
    fun removePlayer(player: ServerPlayer)
    fun clearGame(gameUuid: UUID)
}
