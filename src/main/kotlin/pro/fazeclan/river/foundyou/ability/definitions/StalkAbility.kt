package pro.fazeclan.river.foundyou.ability.definitions

import net.casual.arcade.events.server.player.PlayerLeaveEvent
import net.casual.arcade.events.server.player.PlayerJoinEvent
import net.casual.arcade.events.server.player.PlayerTickEvent
import net.casual.arcade.utils.TimeUtils.Ticks
import net.minecraft.core.particles.DustParticleOptions
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.phys.Vec3
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.ability.Ability
import pro.fazeclan.river.foundyou.event.GameAddPlayerEvent
import pro.fazeclan.river.foundyou.event.GameRemovePlayerEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.util.RoleUtil
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class StalkAbility : Ability(FoundYou.id("stalk"),
    ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.withDefaultNamespace("gray_candle")).orElse(Items.CANDLE))
) {

    override fun registerEvents(game: FoundYouGame) {
        val activeStalkers = ConcurrentHashMap.newKeySet<UUID>()
        val lastStepAt = ConcurrentHashMap<UUID, Long>()
        val lastPos = ConcurrentHashMap<UUID, Vec3>()

        fun setSeekerGlowAccordingToSneak(seeker: ServerPlayer) {
            if (!hasAbility(seeker, game)) return
            if (seeker.isSpectator) {
                seeker.removeEffect(MobEffects.GLOWING)
                return
            }
            if (seeker.isShiftKeyDown) {
                seeker.removeEffect(MobEffects.GLOWING)
            } else {
                seeker.addEffect(MobEffectInstance(MobEffects.GLOWING, MobEffectInstance.INFINITE_DURATION, 0, false, false, true))
            }
        }

        fun scheduleGlowCheck(player: ServerPlayer) {
            game.scheduler.schedule(20.Ticks) {
                if (game.closed || !activeStalkers.contains(player.uuid)) return@schedule
                setSeekerGlowAccordingToSneak(player)
                scheduleGlowCheck(player)
            }
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            activeStalkers.add(event.player.uuid)
            scheduleGlowCheck(event.player)
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            activeStalkers.remove(event.player.uuid)
        }

        game.events.register<PlayerJoinEvent> { event ->
            if (hasAbility(event.player, game)) {
                setSeekerGlowAccordingToSneak(event.player)
            }
        }

        game.events.register<PlayerLeaveEvent> { event ->
            lastStepAt.remove(event.player.uuid)
            lastPos.remove(event.player.uuid)
        }

        game.events.register<PlayerTickEvent> { event ->
            val mover = event.player
            val currentPos = mover.position()
            val prevPos = lastPos.put(mover.uuid, currentPos) ?: return@register

            if (!isRunner(mover, game)) return@register
            if (!RoleUtil.isAlive(mover)) return@register

            val minMoveDist = getDefaultDouble(game, "minimum_movement", 0.2)
            if (prevPos.distanceToSqr(currentPos) < minMoveDist * minMoveDist) return@register

            val stepCooldownMs = (getDefaultDouble(game, "cooldown", 0.2) * 1000.0).toLong()
            val now = System.currentTimeMillis()
            val last = lastStepAt.getOrDefault(mover.uuid, 0L)
            if (now - last < stepCooldownMs) return@register
            lastStepAt[mover.uuid] = now

            val r = getDefaultInt(game, "particle.red", 220) and 0xFF
            val g = getDefaultInt(game, "particle.green", 220) and 0xFF
            val b = getDefaultInt(game, "particle.blue", 220) and 0xFF
            val colorInt = (r shl 16) or (g shl 8) or b
            val footDust = DustParticleOptions(colorInt, getDefaultDouble(game, "particle.size", 1.0).toFloat())
            val viewRangeSq = getDefaultDouble(game, "view_range", 24.0).let { it * it }

            val stepY = mover.y + 0.05
            for (viewer in game.level.players()) {
                if (viewer == mover) continue
                if (!hasAbility(viewer, game)) continue
                if (!RoleUtil.isAlive(viewer)) continue
                if (viewer.distanceToSqr(mover) > viewRangeSq) continue

                game.level.sendParticles(viewer, footDust, true, false, mover.x + 0.15, stepY, mover.z + 0.1, 3, 0.02, 0.0, 0.02, 0.0)
                game.level.sendParticles(viewer, footDust, true, false, mover.x - 0.15, stepY, mover.z - 0.1, 3, 0.02, 0.0, 0.02, 0.0)
            }
        }
    }
}
