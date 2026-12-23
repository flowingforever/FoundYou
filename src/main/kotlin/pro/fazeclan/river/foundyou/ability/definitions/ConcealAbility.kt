package pro.fazeclan.river.foundyou.ability.definitions

import net.casual.arcade.utils.TimeUtils.Ticks
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.ability.Ability
import pro.fazeclan.river.foundyou.condition.TimedUseHudCondition
import pro.fazeclan.river.foundyou.event.AbilityEvent
import pro.fazeclan.river.foundyou.event.GameAddPlayerEvent
import pro.fazeclan.river.foundyou.event.GameRemovePlayerEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.util.FormattingUtil

class ConcealAbility : Ability(FoundYou.id("conceal"), ItemStack(Items.BARRIER)) {

    override fun registerEvents(game: FoundYouGame) {
        game.events.register<AbilityEvent> { event ->
            if (event.game != game || event.expectedAbility != id) return@register

            val player = event.player
            val maxUses = getDefaultInt(game, "uses", 2)
            val condition = game.hud.getOrCreatePlayer(player.uuid, "${id}_ability") {
                TimedUseHudCondition(maxUses = maxUses, useHudProvider = { "" })
            }
            if (!condition.isAvailable) return@register

            val cooldown = getDefaultInt(game, "cooldown", 30)
            condition.duration = cooldown * 20L
            condition.increaseUses()

            condition.useHudProvider = { tc ->
                val secs = (tc.duration / 20L) + 1L
                when {
                    tc.uses >= tc.maxUses -> "<dark_gray>░ <gray>Depleted.</gray></dark_gray> ${buildUses(tc.maxUses, tc.uses)}"
                    tc.duration <= 0L -> "<dark_gray>░ <green>Ready!</green></dark_gray> ${buildUses(tc.maxUses, tc.uses)}"
                    else -> "<dark_gray>░ <red>${secs}s</red></dark_gray> ${buildUses(tc.maxUses, tc.uses)}"
                }
            }

            val duration = getDefaultInt(game, "duration", 8)
            player.addEffect(MobEffectInstance(MobEffects.INVISIBILITY, duration * 20, 0, false, false, true))
            hideArmor(game, player)

            game.scheduler.schedule((duration * 20).Ticks) {
                if (game.closed) return@schedule
                showArmor(game, player)
            }

            player.sendSystemMessage(
                FormattingUtil.translateFor(
                    player,
                    "ability.foundyou.conceal.activated",
                    FormattingUtil.unparsed("duration", duration),
                    FormattingUtil.unparsed("remaining", condition.maxUses - condition.uses)
                )
            )
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            val maxUses = getDefaultInt(game, "uses", 2)
            initializeAbilityUsesCondition(event, maxUses) {
                "<dark_gray>░ <green>Ready!</green></dark_gray> ${buildUses(maxUses, 0)}"
            }
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            game.hud.removePlayerCondition(event.player.uuid, "${id}_ability")
        }
    }
}
