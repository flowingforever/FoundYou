package pro.fazeclan.river.foundyou.ability.definitions

import net.minecraft.core.particles.DustParticleOptions
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.entity.LivingEntity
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
import kotlin.math.max

class ScrapshotAbility : Ability(FoundYou.id("scrapshot"), ItemStack(Items.CROSSBOW)) {

    override fun registerEvents(game: FoundYouGame) {
        game.events.register<AbilityEvent> { event ->
            if (event.game != game || event.expectedAbility != id) return@register

            val player = event.player
            val condition = game.hud.getOrCreatePlayer(player.uuid, "${id}_ability") {
                TimedHudCondition(hudProvider = { "" })
            }
            if (!condition.isAvailable) return@register

            val crossbow = player.mainHandItem
            if (!crossbow.`is`(Items.CROSSBOW)) return@register
            if (player.cooldowns.isOnCooldown(crossbow)) return@register
            if (!consumeArrow(player)) return@register

            val cooldown = getDefaultInt(game, "cooldown", 30)
            condition.hudProvider = { tc ->
                val secs = (tc.duration / 20L) + 1L
                if (tc.duration <= 0L) {
                    "<gold>\uD83C\uDFF9 <green>Ready!</green></gold>"
                } else {
                    "<gold>\uD83C\uDFF9 <red>${secs}s</red></gold>"
                }
            }
            condition.duration = cooldown * 20L

            game.level.playSound(null, player.x, player.y, player.z, SoundEvents.ARROW_HIT, SoundSource.PLAYERS, 1.0f, 0.5f)
            val chainBreak = BuiltInRegistries.SOUND_EVENT.getOptional(Identifier.withDefaultNamespace("block.chain.break")).orElse(SoundEvents.ARROW_HIT)
            game.level.playSound(null, player.x, player.y, player.z, chainBreak, SoundSource.PLAYERS, 1.0f, 0.5f)

            fireParticleBeam(game, player)
            applyRecoil(game, player)

            player.cooldowns.addCooldown(crossbow, getDefaultInt(game, "crossbow_cooldown", 5) * 20)
            player.sendSystemMessage(
                FormattingUtil.translateFor(
                    player,
                    "ability.foundyou.scrapshot.fired",
                    FormattingUtil.unparsed("cooldown", cooldown)
                )
            )
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            initializeAbilityCondition(event) { "<gold>\uD83C\uDFF9 <green>Ready!</green></gold>" }
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            game.hud.removePlayerCondition(event.player.uuid, "${id}_ability")
        }
    }

    private fun consumeArrow(player: ServerPlayer): Boolean {
        val inv = player.inventory
        for (i in 0 until inv.containerSize) {
            val stack = inv.getItem(i)
            if (stack.`is`(Items.ARROW) && stack.count > 0) {
                stack.shrink(1)
                return true
            }
        }
        return false
    }

    private fun fireParticleBeam(game: FoundYouGame, player: ServerPlayer) {
        val level = game.level
        val start = player.eyePosition
        val direction = player.lookAngle.normalize()
        val maxRange = getDefaultDouble(game, "beam_range", 5.0)
        val hitboxSize = getDefaultDouble(game, "hitbox_size", 0.35)
        val end = start.add(direction.scale(maxRange))

        val blockHit = level.clip(ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
        val blockDist = if (blockHit.type != HitResult.Type.MISS) blockHit.location.distanceTo(start) else maxRange
        val clampedEnd = start.add(direction.scale(blockDist))

        val searchBox = AABB(start, clampedEnd).inflate(hitboxSize + 1.0)
        val entityHit = ProjectileUtil.getEntityHitResult(
            level,
            player,
            start,
            clampedEnd,
            searchBox,
            { entity -> entity is LivingEntity && entity != player && entity.isAlive },
            hitboxSize.toFloat()
        )

        val beamLength = if (entityHit != null && entityHit.entity is LivingEntity) {
            val target = entityHit.entity as LivingEntity
            target.hurtServer(level, level.damageSources().playerAttack(player), getDefaultDouble(game, "damage", 12.0).toFloat())
            entityHit.location.distanceTo(start)
        } else {
            blockDist
        }

        val r = getDefaultInt(game, "particle.red", 255) and 0xFF
        val g = getDefaultInt(game, "particle.green", 125) and 0xFF
        val b = getDefaultInt(game, "particle.blue", 20) and 0xFF
        val colorInt = (r shl 16) or (g shl 8) or b
        val dust = DustParticleOptions(colorInt, getDefaultDouble(game, "particle.size", 1.25).toFloat())

        val step = getDefaultDouble(game, "beam_step", 0.25).coerceAtLeast(0.05)
        var distance = 0.0
        while (distance <= beamLength) {
            val pos = start.add(direction.scale(distance))
            level.sendParticles(dust, pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0)
            distance += step
        }
    }

    private fun applyRecoil(game: FoundYouGame, player: ServerPlayer) {
        val raw = player.lookAngle.normalize().scale(-getDefaultDouble(game, "recoil_strength", 1.29))
        val recoil = Vec3(raw.x, max(raw.y, getDefaultDouble(game, "recoil_verticality", 0.34)), raw.z)
        player.deltaMovement = recoil
        player.syncVelocity = true
    }
}
