package pro.fazeclan.river.foundyou.event

import net.casual.arcade.events.common.ServerSideEvent
import net.minecraft.server.level.ServerPlayer
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.role.Faction

data class GamePlayerLoseEvent(
    val game: FoundYouGame,
    val player: ServerPlayer,
    val faction: Faction
) : ServerSideEvent
