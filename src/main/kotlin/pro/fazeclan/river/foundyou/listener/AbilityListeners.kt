package pro.fazeclan.river.foundyou.listener

import net.casual.arcade.events.GlobalEventHandler
import net.casual.arcade.events.server.player.PlayerSwapOffhandEvent
import net.minecraft.world.effect.MobEffects
import pro.fazeclan.river.foundyou.event.AbilityEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.util.RoleUtil

object AbilityListeners {

    fun register(game: FoundYouGame) {
        game.events.register<PlayerSwapOffhandEvent> { event ->
            val player = event.player
            if (player.isSpectator) return@register
            val role = RoleUtil.getRole(player, game.values) ?: return@register
            if (player.hasEffect(MobEffects.UNLUCK)) return@register

            for (abilityId in role.abilities) {
                GlobalEventHandler.Server.broadcast(AbilityEvent(game, player, abilityId))
                if (!event.isCancelled()) {
                    event.cancel()
                }
            }
        }
    }
}
