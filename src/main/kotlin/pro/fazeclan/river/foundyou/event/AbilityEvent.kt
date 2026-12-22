package pro.fazeclan.river.foundyou.event

import net.casual.arcade.events.common.ServerSideEvent
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import pro.fazeclan.river.foundyou.game.FoundYouGame

data class AbilityEvent(
    val game: FoundYouGame,
    val player: ServerPlayer,
    val expectedAbility: Identifier
) : ServerSideEvent
