package pro.fazeclan.river.foundyou.ability.definitions

import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.ability.Ability
import pro.fazeclan.river.foundyou.condition.TimedHudCondition
import pro.fazeclan.river.foundyou.event.AbilityEvent
import pro.fazeclan.river.foundyou.event.GameAddPlayerEvent
import pro.fazeclan.river.foundyou.event.GameRemovePlayerEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.util.RoleUtil

class MuzzleAbility : Ability(FoundYou.id("muzzle"), ItemStack(Items.WOOL.white)) {

    override fun registerEvents(game: FoundYouGame) {
        game.events.register<AbilityEvent> { event ->
            if (event.game != game || event.expectedAbility != id) return@register
            val player = event.player

            val condition = game.hud.getOrCreatePlayer(player.uuid, "${id}_ability") {
                TimedHudCondition(hudProvider = { "" })
            }
            if (!condition.isAvailable) return@register

            condition.duration = getDefaultInt(game, "cooldown", 45) * 20L

            val range = getDefaultDouble(game, "range", 7.0)
            val rangeSq = range * range
            val duration = getDefaultInt(game, "duration", 10) * 20

            for (victim in game.level.players()) {
                if (victim == player) continue
                if (!RoleUtil.isAlive(victim)) continue
                if (victim.distanceToSqr(player) > rangeSq) continue

                victim.addEffect(MobEffectInstance(MobEffects.UNLUCK, duration, 0, true, false, true))
            }
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            initializeAbilityCondition(event) { sc ->
                if (sc.isAvailable) {
                    "<gray><sprite:items:item/goat_horn> Ready!</gray>"
                } else {
                    "<gray><sprite:items:item/goat_horn> ${sc.duration / 20L}s</gray>"
                }
            }
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game) return@register
            val player = event.player
            player.removeTag("foundyoumuzzled")
            game.hud.removePlayerCondition(player.uuid, "foundyoumuzzled")
            if (!event.role.abilities.contains(id)) return@register
            game.hud.removePlayerCondition(player.uuid, "${id}_ability")
        }
    }
}
