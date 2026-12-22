package pro.fazeclan.river.foundyou.event

import net.casual.arcade.events.common.ServerSideEvent
import net.minecraft.server.level.ServerPlayer
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.role.Role

open class GamePlayerDeathEvent(
    val game: FoundYouGame,
    val player: ServerPlayer,
    val role: Role
) : ServerSideEvent
