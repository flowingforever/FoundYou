package pro.fazeclan.river.foundyou.ability.definitions

import net.minecraft.core.particles.DustParticleOptions
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.projectile.ProjectileUtil
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.ability.Ability
import pro.fazeclan.river.foundyou.condition.TimedHudCondition
import pro.fazeclan.river.foundyou.event.AbilityEvent
import pro.fazeclan.river.foundyou.event.GameAddPlayerEvent
import pro.fazeclan.river.foundyou.event.GameRemovePlayerEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.util.FormattingUtil
import pro.fazeclan.river.foundyou.util.RoleUtil

class LaserbeamAbility : Ability(FoundYou.id("laser"), ItemStack(Items.SOUL_LANTERN)) {

    companion object {
        private const val SPEED_DURATION_TICKS = 4 * 20
        private const val GLOWING_DURATION_TICKS = 2 * 20
        private val BLUE_DUST = DustParticleOptions(0x2828E1, 1.1f)
    }

    override fun registerEvents(game: FoundYouGame) {
        game.events.register<AbilityEvent> { event ->
            if (event.game != game || event.expectedAbility != id) return@register

            val player = event.player
            val condition = game.hud.getOrCreatePlayer(player.uuid, "${id}_ability") {
                TimedHudCondition(hudProvider = { "" })
            }
            if (!condition.isAvailable) return@register

            var cooldown = getDefaultInt(game, "failed_cooldown", 20)
            condition.hudProvider = { tc ->
                val secs = (tc.duration / 20L) + 1L
                if (tc.duration <= 0L) {
                    "<blue>⧈ <green>Ready!</green></blue>"
                } else {
                    "<blue>⧈ <red>${secs}s</red></blue>"
                }
            }

            game.level.playSound(null, player.x, player.y, player.z, SoundEvents.TRIAL_SPAWNER_OMINOUS_ACTIVATE, SoundSource.PLAYERS, 1.0f, 2.0f)

            if (fireBeam(game, player)) {
                cooldown = getDefaultInt(game, "success_cooldown", 3)
                game.level.playSound(null, player.x, player.y, player.z, SoundEvents.TRIAL_SPAWNER_OPEN_SHUTTER, SoundSource.PLAYERS, 1.0f, 2.0f)
            }

            condition.duration = cooldown * 20L
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            initializeAbilityCondition(event) { "<blue>⧈ <green>Ready!</green></blue>" }
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            game.hud.removePlayerCondition(event.player.uuid, "${id}_ability")
        }
    }

    private fun fireBeam(game: FoundYouGame, shooter: ServerPlayer): Boolean {
        val level = game.level
        val start = shooter.position().add(0.0, 1.2, 0.0)
        val direction = shooter.lookAngle.normalize()
        val maxRange = getDefaultDouble(game, "beam_range", 7.0)
        val hitboxSize = getDefaultDouble(game, "hitbox_size", 0.35)
        val end = start.add(direction.scale(maxRange))

        val blockHit = level.clip(ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter))
        val blockDist = if (blockHit.type != HitResult.Type.MISS) blockHit.location.distanceTo(start) else maxRange
        val clampedEnd = start.add(direction.scale(blockDist))

        val searchBox = AABB(start, clampedEnd).inflate(hitboxSize + 1.0)
        val entityHit = ProjectileUtil.getEntityHitResult(
            level,
            shooter,
            start,
            clampedEnd,
            searchBox,
            { entity -> entity is ServerPlayer && entity != shooter && entity.isAlive && !entity.isSpectator },
            hitboxSize.toFloat()
        )

        val beamLength: Double
        val hitPlayer: ServerPlayer?
        if (entityHit != null && entityHit.entity is ServerPlayer) {
            beamLength = entityHit.location.distanceTo(start)
            hitPlayer = entityHit.entity as ServerPlayer
        } else {
            beamLength = blockDist
            hitPlayer = null
        }

        spawnBeamParticles(game, start, direction, beamLength)

        if (hitPlayer == null || hitPlayer.isSpectator) {
            shooter.sendSystemMessage(FormattingUtil.translateFor(shooter, "ability.foundyou.laser.missed"))
            return false
        }

        handleSuccessfulHit(game, shooter, hitPlayer)
        return true
    }

    private fun spawnBeamParticles(game: FoundYouGame, start: Vec3, direction: Vec3, beamLength: Double) {
        val step = getDefaultDouble(game, "beam_step", 0.2).coerceAtLeast(0.05)
        var distance = 0.0
        while (distance <= beamLength) {
            val pos = start.add(direction.scale(distance))
            game.level.sendParticles(BLUE_DUST, pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0)
            distance += step
        }
    }

    private fun handleSuccessfulHit(game: FoundYouGame, shooter: ServerPlayer, target: ServerPlayer) {
        target.hurtServer(game.level, game.level.damageSources().playerAttack(shooter), getDefaultDouble(game, "damage", 6.0).toFloat())
        shooter.addEffect(MobEffectInstance(MobEffects.SPEED, SPEED_DURATION_TICKS, 0, false, false, true))

        val revealRadius = getDefaultDouble(game, "reveal_radius", 7.0)
        val radiusSq = revealRadius * revealRadius
        for (nearby in game.level.players()) {
            if (nearby.position().distanceToSqr(target.position()) > radiusSq && !nearby.isSpectator) continue
            if (!RoleUtil.isAlive(nearby)) continue
            nearby.addEffect(MobEffectInstance(MobEffects.GLOWING, GLOWING_DURATION_TICKS, 0, false, false, true))
        }

        shooter.sendSystemMessage(
            FormattingUtil.translateFor(
                shooter,
                "ability.foundyou.laser.hit",
                FormattingUtil.unparsed("target", target.scoreboardName)
            )
        )
    }
}
