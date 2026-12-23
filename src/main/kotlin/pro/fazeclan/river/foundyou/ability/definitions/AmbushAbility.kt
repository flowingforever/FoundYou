package pro.fazeclan.river.foundyou.ability.definitions

import net.casual.arcade.events.server.player.PlayerDamageEvent
import net.casual.arcade.events.server.player.PlayerLeaveEvent
import net.casual.arcade.utils.TimeUtils.Ticks
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.phys.Vec3
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.ability.Ability
import pro.fazeclan.river.foundyou.condition.TimedHudCondition
import pro.fazeclan.river.foundyou.event.AbilityEvent
import pro.fazeclan.river.foundyou.event.GameAddPlayerEvent
import pro.fazeclan.river.foundyou.event.GameRemovePlayerEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.util.FormattingUtil
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class AmbushAbility : Ability(FoundYou.id("ambush"), ItemStack(Items.GOLDEN_AXE)) {

    override fun registerEvents(game: FoundYouGame) {
        val activeUntil = ConcurrentHashMap<UUID, Long>()
        val hiddenArrowCounts = ConcurrentHashMap<UUID, Int>()

        fun reveal(player: ServerPlayer) {
            player.removeEffect(MobEffects.INVISIBILITY)
            showArmor(game, player)
            hiddenArrowCounts.remove(player.uuid)?.let { player.arrowCount = it }
            player.addEffect(
                MobEffectInstance(
                    MobEffects.GLOWING,
                    MobEffectInstance.INFINITE_DURATION,
                    0,
                    false,
                    false,
                    true
                )
            )
            activeUntil.remove(player.uuid)
        }

        game.events.register<AbilityEvent> { event ->
            if (event.game != game || event.expectedAbility != id) return@register

            val player = event.player
            val condition = game.hud.getOrCreatePlayer(player.uuid, "${id}_ability") {
                TimedHudCondition(hudProvider = { "" })
            }
            if (!condition.isAvailable) return@register

            val duration = getDefaultInt(game, "duration", 10)
            val now = System.currentTimeMillis()
            val until = activeUntil[player.uuid]
            if (until != null && until > now) {
                player.sendSystemMessage(FormattingUtil.translateFor(player, "ability.foundyou.ambush.already_active"))
                return@register
            }

            val cooldown = getDefaultInt(game, "cooldown", 90)
            condition.hudProvider = { tc ->
                val secs = (tc.duration / 20L) + 1L
                if (tc.duration <= 0L) {
                    "<gray>☠ <green>Ready!</green></gray>"
                } else {
                    "<gray>☠ <red>${secs}s</red></gray>"
                }
            }
            condition.duration = cooldown * 20L

            game.level.playSound(null, player.x, player.y, player.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.0f, 0.8f)

            activeUntil[player.uuid] = now + (duration * 1000L)

            player.addEffect(MobEffectInstance(MobEffects.INVISIBILITY, duration * 20, 0, false, false, true))
            player.addEffect(MobEffectInstance(MobEffects.SPEED, duration * 20, 0, false, false, true))

            hideArmor(game, player)
            hiddenArrowCounts[player.uuid] = player.arrowCount
            player.arrowCount = 0
            player.removeEffect(MobEffects.GLOWING)

            player.sendSystemMessage(
                FormattingUtil.translateFor(
                    player,
                    "ability.foundyou.ambush.activated",
                    FormattingUtil.unparsed("duration", duration)
                )
            )

            game.scheduler.schedule((duration * 20).Ticks) {
                if (game.closed) return@schedule
                if (activeUntil.remove(player.uuid) != null) {
                    reveal(player)
                }
            }
        }

        game.events.register<PlayerDamageEvent>(priority = 60) { event ->
            if (event.isCancelled()) return@register
            val victim = event.player
            val attacker = event.source.entity as? ServerPlayer

            if (attacker != null && activeUntil.containsKey(attacker.uuid)) {
                if (isBehindPlayer(game, attacker, victim)) {
                    game.level.playSound(null, attacker.x, attacker.y, attacker.z, SoundEvents.GHAST_SCREAM, SoundSource.PLAYERS, 1.0f, 0.8f)
                    event.amount = (event.amount * getDefaultDouble(game, "backstab_multiplier", 1.5)).toFloat()
                } else {
                    game.level.playSound(null, attacker.x, attacker.y, attacker.z, SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.PLAYERS, 1.0f, 1.0f)
                    event.amount = (event.amount * getDefaultDouble(game, "normal_hit_multiplier", 0.75)).toFloat()
                }
                reveal(attacker)
            }

            if (activeUntil.containsKey(victim.uuid)) {
                reveal(victim)
                val glassBreak = BuiltInRegistries.SOUND_EVENT.getOptional(Identifier.withDefaultNamespace("block.glass.break")).orElse(SoundEvents.FIRE_EXTINGUISH)
                game.level.playSound(null, victim.x, victim.y, victim.z, glassBreak, SoundSource.PLAYERS, 1.0f, 0.1f)
                victim.addEffect(
                    MobEffectInstance(
                        MobEffects.WEAKNESS,
                        getDefaultInt(game, "punish_duration", 5) * 20,
                        0,
                        false,
                        false,
                        true
                    )
                )
            }
        }

        game.events.register<PlayerLeaveEvent> { event ->
            event.player.removeEffect(MobEffects.INVISIBILITY)
            activeUntil.remove(event.player.uuid)
            hiddenArrowCounts.remove(event.player.uuid)
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            initializeAbilityCondition(event) {
                "<gray>☠ <green>Ready!</green></gray>"
            }
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            activeUntil.remove(event.player.uuid)
            hiddenArrowCounts.remove(event.player.uuid)
            game.hud.removePlayerCondition(event.player.uuid, "${id}_ability")
        }
    }

    private fun isBehindPlayer(game: FoundYouGame, attacker: ServerPlayer, victim: ServerPlayer): Boolean {
        val victimFacing = Vec3(victim.lookAngle.x, 0.0, victim.lookAngle.z)
        val victimToAttacker = Vec3(attacker.x - victim.x, 0.0, attacker.z - victim.z)
        if (victimFacing.lengthSqr() == 0.0 || victimToAttacker.lengthSqr() == 0.0) return false
        val behindDot = victimFacing.normalize().scale(-1.0).dot(victimToAttacker.normalize())
        return behindDot >= getDefaultDouble(game, "backstab_dot_threshold", 0.5)
    }
}
