package pro.fazeclan.river.foundyou.ability.definitions

import net.casual.arcade.utils.TimeUtils.Ticks
import net.casual.arcade.utils.player.sendSound
import net.casual.arcade.utils.player.sendTitle
import net.casual.arcade.utils.player.setTitleAnimation
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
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
import pro.fazeclan.river.foundyou.util.FormattingUtil
import pro.fazeclan.river.foundyou.util.RoleUtil
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class EnragedShriekAbility : Ability(FoundYou.id("shriek"), ItemStack(Items.SCULK_SHRIEKER)) {

    override fun registerEvents(game: FoundYouGame) {
        val charging = ConcurrentHashMap.newKeySet<UUID>()

        game.events.register<AbilityEvent> { event ->
            if (event.game != game || event.expectedAbility != id) return@register

            val player = event.player
            if (charging.contains(player.uuid)) {
                player.sendSystemMessage(FormattingUtil.translateFor(player, "ability.foundyou.shriek.already_charging"))
                return@register
            }

            val condition = game.hud.getOrCreatePlayer(player.uuid, "${id}_ability") {
                TimedHudCondition(hudProvider = { "" })
            }
            if (!condition.isAvailable) return@register

            val cooldown = getDefaultInt(game, "cooldown", 35)
            condition.hudProvider = { tc ->
                val secs = (tc.duration / 20L) + 1L
                if (tc.duration <= 0L) {
                    "<aqua>☄ <green>Ready!</green></aqua>"
                } else {
                    "<aqua>☄ <red>${secs}s</red></aqua>"
                }
            }

            val charge = getDefaultInt(game, "charge", 3)
            val range = getDefaultDouble(game, "glowing_range", 25.0)
            val rangeSq = range * range

            for (victim in game.level.players()) {
                if (victim.distanceToSqr(player) > rangeSq) continue
                if (isRunner(victim, game)) {
                    victim.sendTitle(
                        FormattingUtil.parse(""),
                        FormattingUtil.translateFor(victim, "ability.foundyou.shriek.incoming")
                    )
                    victim.addEffect(MobEffectInstance(MobEffects.GLOWING, charge * 20, 0, false, false, true))
                }
            }

            sendChargeFrame(player, 0)
            player.sendSound(SoundEvents.SCULK_SHRIEKER_SHRIEK, source = SoundSource.PLAYERS, volume = 3.0f, pitch = 1.0f)

            charging.add(player.uuid)

            fun scheduleChargeStep(step: Int) {
                game.scheduler.schedule(20.Ticks) {
                    if (game.closed || !charging.contains(player.uuid)) return@schedule
                    if (step < charge) {
                        sendChargeFrame(player, step)
                        scheduleChargeStep(step + 1)
                    } else {
                        sendChargeFrame(player, charge)
                        charging.remove(player.uuid)
                        fireShriek(game, player)
                        condition.duration = cooldown * 20L
                    }
                }
            }

            scheduleChargeStep(1)
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            initializeAbilityCondition(event) { "<aqua>☄ <green>Ready!</green></aqua>" }
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            charging.remove(event.player.uuid)
            game.hud.removePlayerCondition(event.player.uuid, "${id}_ability")
        }
    }

    private fun fireShriek(game: FoundYouGame, user: ServerPlayer) {
        val eye = user.eyePosition
        val dir = user.lookAngle.normalize()
        val level = game.level

        level.playSound(null, eye.x, eye.y, eye.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 2.0f, 1.0f)

        val maxDist = getDefaultDouble(game, "range", 15.0)
        val step = getDefaultDouble(game, "step", 0.5)
        val hitRadiusSq = getDefaultDouble(game, "hit_radius", 1.0)

        var d = 0.0
        while (d <= maxDist) {
            val point = eye.add(dir.scale(d))
            level.sendParticles(ParticleTypes.SONIC_BOOM, point.x, point.y, point.z, 1, 0.0, 0.0, 0.0, 0.0)
            level.sendParticles(ParticleTypes.WAX_OFF, point.x, point.y, point.z, 2, 0.05, 0.05, 0.05, 0.0)

            for (target in level.players()) {
                if (target == user) continue
                if (!isRunner(target, game)) continue
                if (!RoleUtil.isAlive(target)) continue

                val targetCenter = target.position().add(0.0, 1.0, 0.0)
                if (point.distanceToSqr(targetCenter) <= hitRadiusSq) {
                    target.hurtServer(level, level.damageSources().playerAttack(user), 16.0f)
                    target.addEffect(MobEffectInstance(MobEffects.WEAKNESS, 10 * 20, 1, false, false, true))
                    target.addEffect(MobEffectInstance(MobEffects.GLOWING, 5 * 20, 0, false, false, true))
                    target.addEffect(MobEffectInstance(MobEffects.SLOWNESS, 5 * 20, 0, false, false, true))

                    level.sendParticles(ParticleTypes.SONIC_BOOM, targetCenter.x, targetCenter.y, targetCenter.z, 10, 0.2, 0.2, 0.2, 0.01)
                    level.playSound(null, target.x, target.y, target.z, SoundEvents.SKELETON_HORSE_DEATH, SoundSource.PLAYERS, 1.0f, 0.6f)
                    return
                }
            }
            d += step
        }
    }

    private fun sendChargeFrame(user: ServerPlayer, filled: Int) {
        val boxes = arrayOf("⬛", "⬛", "⬛")
        for (i in 0 until minOf(filled, 3)) {
            boxes[i] = "\uD83D\uDFE6"
        }
        val bar = "<dark_gray>[ </dark_gray><dark_aqua>${boxes[0]} ${boxes[1]} ${boxes[2]}</dark_aqua><dark_gray> ]</dark_gray>"
        user.setTitleAnimation(0.Ticks, 25.Ticks, 5.Ticks)
        user.sendTitle(FormattingUtil.parse(""), FormattingUtil.parse(bar))
    }
}
