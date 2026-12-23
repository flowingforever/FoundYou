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

class DisplacementAbility : Ability(FoundYou.id("displacement"), ItemStack(Items.SPIDER_EYE)) {

    override fun registerEvents(game: FoundYouGame) {
        game.events.register<AbilityEvent> { event ->
            if (event.game != game || event.expectedAbility != id) return@register

            val player = event.player
            val condition = game.hud.getOrCreatePlayer(player.uuid, "${id}_ability") {
                TimedHudCondition(hudProvider = { "" })
            }
            if (!condition.isAvailable) return@register

            val cooldown = getDefaultInt(game, "cooldown", 40)
            condition.hudProvider = { tc ->
                val secs = (tc.duration / 20L) + 1L
                if (tc.duration <= 0L) {
                    "<aqua>⏩ <green>Ready!</green></aqua>"
                } else {
                    "<aqua>⏩ <red>${secs}s</red></aqua>"
                }
            }
            condition.duration = cooldown * 20L

            player.addEffect(
                MobEffectInstance(
                    MobEffects.SPEED,
                    getDefaultInt(game, "speed.duration", 3) * 20,
                    getDefaultInt(game, "speed.amplifier", 2),
                    false,
                    false,
                    true
                )
            )
            player.addEffect(
                MobEffectInstance(
                    MobEffects.WEAKNESS,
                    getDefaultInt(game, "weakness.duration", 4) * 20,
                    getDefaultInt(game, "weakness.amplifier", 3),
                    false,
                    false,
                    true
                )
            )
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            initializeAbilityCondition(event) { "<aqua>⏩ <green>Ready!</green></aqua>" }
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            game.hud.removePlayerCondition(event.player.uuid, "${id}_ability")
        }
    }
}
