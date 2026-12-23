package pro.fazeclan.river.foundyou.ability.definitions

import net.minecraft.core.component.DataComponents
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.alchemy.PotionContents
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.ability.Ability
import pro.fazeclan.river.foundyou.condition.TimedUseHudCondition
import pro.fazeclan.river.foundyou.event.AbilityEvent
import pro.fazeclan.river.foundyou.event.GameAddPlayerEvent
import pro.fazeclan.river.foundyou.event.GameRemovePlayerEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.util.FormattingUtil
import java.util.Optional

class AdrenalineAbility : Ability(FoundYou.id("adrenaline"),
    ItemStack(Items.POTION).apply {
        set(DataComponents.POTION_CONTENTS, PotionContents(Optional.empty(), Optional.of(0x33EBFF), emptyList(), Optional.empty()))
    }
) {

    override fun registerEvents(game: FoundYouGame) {
        game.events.register<AbilityEvent> { event ->
            if (event.game != game || event.expectedAbility != id) return@register

            val player = event.player
            val cooldown = getDefaultInt(game, "cooldown", 30) * 20L
            val maxUses = getDefaultInt(game, "uses", 2)
            val speedDuration = getDefaultInt(game, "duration", 5)

            val condition = game.hud.getOrCreatePlayer(player.uuid, "${id}_ability") {
                TimedUseHudCondition(maxUses = maxUses, useHudProvider = { "" })
            }
            if (!condition.isAvailable) return@register

            condition.duration = cooldown
            player.addEffect(MobEffectInstance(MobEffects.SPEED, speedDuration * 20, 1, false, false, true))
            condition.increaseUses()

            condition.useHudProvider = { tc ->
                val secs = (tc.duration / 20L) + 1L
                when {
                    tc.uses >= tc.maxUses -> "<yellow>⚡ <gray>Depleted.</gray></yellow> ${buildUses(tc.maxUses, tc.uses)}"
                    tc.duration <= 0L -> "<yellow>⚡ <green>Ready!</green></yellow> ${buildUses(tc.maxUses, tc.uses)}"
                    else -> "<yellow>⚡ <red>${secs}s</red></yellow> ${buildUses(tc.maxUses, tc.uses)}"
                }
            }

            player.sendSystemMessage(
                FormattingUtil.translateFor(
                    player,
                    "ability.foundyou.adrenaline.activated",
                    FormattingUtil.unparsed("duration", speedDuration),
                    FormattingUtil.unparsed("remaining", condition.maxUses - condition.uses)
                )
            )
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            val maxUses = getDefaultInt(game, "uses", 2)
            initializeAbilityUsesCondition(event, maxUses) {
                "<yellow>⚡ <green>Ready!</green></yellow> ${buildUses(maxUses, 0)}"
            }
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            game.hud.removePlayerCondition(event.player.uuid, "${id}_ability")
        }
    }
}
