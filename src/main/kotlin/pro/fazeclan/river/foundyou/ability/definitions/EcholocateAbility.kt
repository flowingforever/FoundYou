package pro.fazeclan.river.foundyou.ability.definitions

import net.casual.arcade.events.server.player.PlayerTickEvent
import net.casual.arcade.utils.TimeUtils.Ticks
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.VibrationParticleOption
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.tags.BlockTags
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.gameevent.EntityPositionSource
import net.minecraft.world.phys.Vec3
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.ability.Ability
import pro.fazeclan.river.foundyou.event.GameAddPlayerEvent
import pro.fazeclan.river.foundyou.event.GameRemovePlayerEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.util.RoleUtil
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min

class EcholocateAbility : Ability(FoundYou.id("echolocate"), ItemStack(Items.SCULK_SENSOR)) {

    override fun registerEvents(game: FoundYouGame) {
        val activeHolders = ConcurrentHashMap.newKeySet<UUID>()
        val lastPingAt = ConcurrentHashMap<UUID, Long>()
        val lastPos = ConcurrentHashMap<UUID, Vec3>()

        fun scheduleEchoTick(player: ServerPlayer) {
            game.scheduler.schedule(10.Ticks) {
                if (game.closed || !activeHolders.contains(player.uuid)) return@schedule

                if (!player.isSpectator) {
                    if (player.isShiftKeyDown) {
                        player.addEffect(MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false, true))
                        player.addEffect(MobEffectInstance(MobEffects.SPEED, 40, 9, false, false, true))
                        player.removeEffect(MobEffects.SLOWNESS)
                    } else {
                        player.removeEffect(MobEffects.BLINDNESS)
                        player.removeEffect(MobEffects.SPEED)
                        player.addEffect(MobEffectInstance(MobEffects.SLOWNESS, 40, 49, false, false, true))
                    }
                }

                player.removeEffect(MobEffects.GLOWING)
                player.setGlowingTag(false)

                val r2 = getDefaultDouble(game, "radius", 25.0).let { it * it }
                for (victim in game.level.players()) {
                    if (!RoleUtil.isAlive(victim)) continue
                    if (victim == player) continue
                    if (!isRunner(victim, game)) continue
                    if (player.distanceToSqr(victim) > r2) continue
                    victim.addEffect(MobEffectInstance(MobEffects.DARKNESS, 40, 0, false, false, true))
                }

                scheduleEchoTick(player)
            }
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            activeHolders.add(event.player.uuid)
            scheduleEchoTick(event.player)
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            activeHolders.remove(event.player.uuid)
        }

        game.events.register<PlayerTickEvent> { event ->
            val mover = event.player
            val currentPos = mover.position()
            val prevPos = lastPos.put(mover.uuid, currentPos) ?: return@register

            if (mover.isShiftKeyDown || !RoleUtil.isAlive(mover)) return@register
            if (prevPos.distanceToSqr(currentPos) < 0.01) return@register
            if (!isRunner(mover, game)) return@register
            if (isSoftBlockUnder(mover)) return@register

            val r2 = getDefaultDouble(game, "radius", 25.0).let { it * it }
            val cooldownMs = getDefaultInt(game, "cooldown", 2) * 1000L

            val now = System.currentTimeMillis()
            val last = lastPingAt.getOrDefault(mover.uuid, 0L)
            if (now - last < cooldownMs) return@register
            lastPingAt[mover.uuid] = now

            for (holder in game.level.players()) {
                if (holder.isSpectator) continue
                if (!hasAbility(holder, game)) continue
                if (holder.distanceToSqr(mover) > r2) continue

                game.level.playSound(null, mover.x, mover.y, mover.z, SoundEvents.SCULK_CLICKING, SoundSource.PLAYERS, 1.0f, 1.0f)
                sendEcholocationPing(game, holder, mover)
            }
        }
    }

    private fun sendEcholocationPing(game: FoundYouGame, holder: ServerPlayer, mover: ServerPlayer) {
        val start = holder.position().add(0.0, 1.0, 0.0)
        val end = mover.position().add(0.0, 1.0, 0.0)
        val travelTicks = min(40, max(10, (start.distanceTo(end) * 2.0).toInt()))
        val option = VibrationParticleOption(EntityPositionSource(mover, 1.0f), travelTicks)
        game.level.sendParticles(holder, option, true, false, start.x, start.y, start.z, 1, 0.0, 0.0, 0.0, 0.0)
    }

    private fun isSoftBlockUnder(player: ServerPlayer): Boolean {
        val pos = BlockPos.containing(player.x, player.y - 0.1, player.z)
        val state = player.level().getBlockState(pos)
        return state.`is`(BlockTags.WOOL) || state.`is`(BlockTags.WOOL_CARPETS)
    }
}
