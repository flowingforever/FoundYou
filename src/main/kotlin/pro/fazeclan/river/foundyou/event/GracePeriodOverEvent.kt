package pro.fazeclan.river.foundyou.event

import net.casual.arcade.events.common.ServerSideEvent
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import pro.fazeclan.river.foundyou.game.FoundYouGame

data class GracePeriodOverEvent(
    val game: FoundYouGame,
    val level: ServerLevel,
    val players: List<ServerPlayer>
) : ServerSideEvent
