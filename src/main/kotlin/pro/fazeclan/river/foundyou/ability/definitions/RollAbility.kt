package pro.fazeclan.river.foundyou.ability.definitions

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
import java.util.concurrent.ThreadLocalRandom

class RollAbility : Ability(FoundYou.id("roll"), ItemStack(Items.VAULT)) {

    override fun registerEvents(game: FoundYouGame) {
        game.events.register<AbilityEvent> { event ->
            if (event.game != game || event.expectedAbility != id) return@register

            val player = event.player
            val maxUses = getDefaultInt(game, "uses", 5)
            val condition = game.hud.getOrCreatePlayer(player.uuid, "${id}_ability") {
                TimedUseHudCondition(maxUses = maxUses, useHudProvider = { "" })
            }
            if (!condition.isAvailable) return@register

            val cooldown = getDefaultInt(game, "cooldown", 45)
            condition.duration = cooldown * 20L
            condition.increaseUses()

            condition.useHudProvider = { tc ->
                val secs = (tc.duration / 20L) + 1L
                when {
                    tc.uses >= tc.maxUses -> "<dark_purple>\uD83E\uDDEA <gray>Depleted.</gray></dark_purple> ${buildUses(tc.maxUses, tc.uses)}"
                    tc.duration <= 0L -> "<dark_purple>\uD83E\uDDEA <green>Ready!</green></dark_purple> ${buildUses(tc.maxUses, tc.uses)}"
                    else -> "<dark_purple>\uD83E\uDDEA <red>${secs}s</red></dark_purple> ${buildUses(tc.maxUses, tc.uses)}"
                }
            }

            when (ThreadLocalRandom.current().nextInt(6)) {
                0 -> {
                    player.addEffect(MobEffectInstance(MobEffects.POISON, 10 * 20, 0, false, false, true))
                    player.sendSystemMessage(FormattingUtil.translateFor(player, "ability.foundyou.roll.poison"))
                }
                1 -> {
                    player.addEffect(MobEffectInstance(MobEffects.WEAKNESS, 10 * 20, 0, false, false, true))
                    player.sendSystemMessage(FormattingUtil.translateFor(player, "ability.foundyou.roll.weakness"))
                }
                2 -> {
                    player.addEffect(MobEffectInstance(MobEffects.DARKNESS, 60 * 20, 0, false, false, true))
                    player.sendSystemMessage(FormattingUtil.translateFor(player, "ability.foundyou.roll.darkness"))
                }
                3 -> {
                    player.addEffect(MobEffectInstance(MobEffects.RESISTANCE, 8 * 20, 2, false, false, true))
                    player.sendSystemMessage(FormattingUtil.translateFor(player, "ability.foundyou.roll.resistance"))
                }
                4 -> {
                    player.addEffect(MobEffectInstance(MobEffects.ABSORPTION, 30 * 20, 2, false, false, true))
                    player.sendSystemMessage(FormattingUtil.translateFor(player, "ability.foundyou.roll.absorption"))
                }
                5 -> {
                    player.addEffect(MobEffectInstance(MobEffects.STRENGTH, 20 * 20, 0, false, false, true))
                    player.sendSystemMessage(FormattingUtil.translateFor(player, "ability.foundyou.roll.strength"))
                }
            }
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            val maxUses = getDefaultInt(game, "uses", 5)
            initializeAbilityUsesCondition(event, maxUses) {
                "<dark_purple>\uD83E\uDDEA <green>Ready!</green></dark_purple> ${buildUses(maxUses, 0)}"
            }
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            game.hud.removePlayerCondition(event.player.uuid, "${id}_ability")
        }
    }
}
