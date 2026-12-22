package pro.fazeclan.river.foundyou.ability.definitions

import net.casual.arcade.utils.TimeUtils.Ticks
import net.casual.arcade.utils.entity.teleportTo
import net.casual.arcade.utils.math.location.Location
import net.casual.arcade.utils.math.location.LocationWithLevel
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.ai.attributes.Attributes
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

class ShrinkAbility : Ability(FoundYou.id("shrink"), ItemStack(Items.ANVIL)) {

    override fun registerEvents(game: FoundYouGame) {
        game.events.register<AbilityEvent> { event ->
            if (event.game != game || event.expectedAbility != id) return@register

            val player = event.player
            val cooldown = getDefaultInt("cooldown", 45) * 20L
            val maxUses = getDefaultInt("uses", 2)
            val abilityDuration = getDefaultInt("duration", 5)

            val condition = game.hud.getOrCreatePlayer(player.uuid, "${id}_ability") {
                TimedUseHudCondition(maxUses = maxUses, useHudProvider = { "" })
            }
            if (!condition.isAvailable) return@register

            val previousLocation = LocationWithLevel(
                Location(player.x, player.y, player.z, player.yRot, player.xRot),
                game.level
            )

            condition.duration = cooldown
            player.addEffect(MobEffectInstance(MobEffects.SPEED, abilityDuration * 20, 1, false, false, true))

            val scaleAttr = player.getAttribute(Attributes.SCALE)
            scaleAttr?.baseValue = getDefaultDouble("small-scale", 0.65)

            game.scheduler.schedule((abilityDuration * 20).Ticks) {
                if (game.closed) return@schedule
                scaleAttr?.baseValue = 1.0
                if (!game.level.noCollision(player, player.boundingBox)) {
                    player.teleportTo(previousLocation)
                }
            }

            condition.increaseUses()
            condition.useHudProvider = { tc ->
                val secs = (tc.duration / 20L) + 1L
                when {
                    tc.uses >= tc.maxUses -> "<dark_aqua>⬇ <gray>Depleted.</gray></dark_aqua> ${buildUses(tc.maxUses, tc.uses)}"
                    tc.duration <= 0L -> "<dark_aqua>⬇ <green>Ready!</green></dark_aqua> ${buildUses(tc.maxUses, tc.uses)}"
                    else -> "<dark_aqua>⬇ <red>${secs}s</red></dark_aqua> ${buildUses(tc.maxUses, tc.uses)}"
                }
            }

            player.sendSystemMessage(
                FormattingUtil.translateFor(
                    player,
                    "ability.foundyou.shrink.activated",
                    FormattingUtil.unparsed("duration", abilityDuration),
                    FormattingUtil.unparsed("remaining", condition.maxUses - condition.uses)
                )
            )
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            val maxUses = getDefaultInt("uses", 2)
            initializeAbilityUsesCondition(event, maxUses) {
                "<dark_aqua>⬇ <green>Ready!</green></dark_aqua> ${buildUses(maxUses, 0)}"
            }
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            val player = event.player
            game.hud.removePlayerCondition(player.uuid, "${id}_ability")
            player.getAttribute(Attributes.SCALE)?.baseValue = 1.0
        }
    }
}
