package pro.fazeclan.river.foundyou.ability.definitions

import net.minecraft.core.particles.ParticleTypes
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.phys.Vec3
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.ability.Ability
import pro.fazeclan.river.foundyou.condition.TimedUseHudCondition
import pro.fazeclan.river.foundyou.event.AbilityEvent
import pro.fazeclan.river.foundyou.event.GameAddPlayerEvent
import pro.fazeclan.river.foundyou.event.GameRemovePlayerEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.util.FormattingUtil

class DashAbility : Ability(FoundYou.id("dash"), ItemStack(Items.RABBIT_FOOT)) {

    override fun registerEvents(game: FoundYouGame) {
        game.events.register<AbilityEvent> { event ->
            if (event.game != game || event.expectedAbility != id) return@register

            val player = event.player
            val cooldown = getDefaultInt(game, "cooldown", 20) * 20L
            val maxUses = getDefaultInt(game, "uses", 3)

            val condition = game.hud.getOrCreatePlayer(player.uuid, "${id}_ability") {
                TimedUseHudCondition(maxUses = maxUses, useHudProvider = { "" })
            }
            if (!condition.isAvailable) return@register

            condition.duration = cooldown
            game.level.playSound(null, player.x, player.y, player.z, SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 1.0f, 2.0f)
            game.level.sendParticles(ParticleTypes.CLOUD, player.x, player.y, player.z, 1, 0.0, 0.0, 0.0, 0.0)

            val look = player.lookAngle
            val horizontal = Vec3(look.x, 0.0, look.z)
            if (horizontal.lengthSqr() > 0.0) {
                val dashVec = horizontal.normalize().scale(getDefaultDouble(game, "magnitude", 1.11))
                player.deltaMovement = dashVec
                player.syncVelocity = true
            }

            player.addEffect(MobEffectInstance(MobEffects.SPEED, 2 * 20, 1, false, false, true))
            player.addEffect(MobEffectInstance(MobEffects.DARKNESS, 5 * 20, 1, false, false, true))

            player.sendSystemMessage(
                FormattingUtil.translateFor(player, "ability.foundyou.dash.activated")
            )
            condition.increaseUses()

            condition.useHudProvider = { tc ->
                val secs = (tc.duration / 20L) + 1L
                when {
                    tc.uses >= tc.maxUses -> "<green>\uD83D\uDC5F <gray>Depleted.</gray></green> ${buildUses(tc.maxUses, tc.uses)}"
                    tc.duration <= 0L -> "<green>\uD83D\uDC5F <green>Ready!</green></green> ${buildUses(tc.maxUses, tc.uses)}"
                    else -> "<green>\uD83D\uDC5F <red>${secs}s</red></green> ${buildUses(tc.maxUses, tc.uses)}"
                }
            }
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            val maxUses = getDefaultInt(game, "uses", 3)
            initializeAbilityUsesCondition(event, maxUses) {
                "<green>\uD83D\uDC5F <green>Ready!</green></green> ${buildUses(maxUses, 0)}"
            }
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            game.hud.removePlayerCondition(event.player.uuid, "${id}_ability")
        }
    }
}
