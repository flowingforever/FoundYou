package pro.fazeclan.river.foundyou.ability.definitions

import net.casual.arcade.events.server.player.PlayerLeaveEvent
import net.casual.arcade.utils.TimeUtils.Ticks
import net.minecraft.core.particles.DustParticleOptions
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
import pro.fazeclan.river.foundyou.util.RoleUtil
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

class TrapAbility : Ability(FoundYou.id("trap"), ItemStack(Items.POINTED_DRIPSTONE)) {

    private data class Trap(
        val position: Vec3,
        val owner: UUID,
        val expiresAt: Long
    )

    override fun registerEvents(game: FoundYouGame) {
        val traps = CopyOnWriteArrayList<Trap>()
        val scannersStarted = AtomicBoolean(false)

        fun ensureScanners() {
            if (!scannersStarted.compareAndSet(false, true)) return

            fun scheduleProximity() {
                game.scheduler.schedule(10.Ticks) {
                    if (game.closed) return@schedule
                    if (traps.isNotEmpty()) {
                        val radiusSq = getDefaultDouble(game, "radius", 3.25).let { it * it }
                        for ((position) in traps) {
                            for (p in game.level.players()) {
                                if (!RoleUtil.isAlive(p)) continue
                                if (p.position().distanceToSqr(position) > radiusSq) continue

                                if (isRunner(p, game)) {
                                    p.addEffect(MobEffectInstance(MobEffects.GLOWING, 2 * 20, 0, false, false, true))
                                    p.addEffect(MobEffectInstance(MobEffects.SLOWNESS, 2 * 20, 2, false, false, true))
                                } else if (isHunter(p, game)) {
                                    p.addEffect(MobEffectInstance(MobEffects.SPEED, 3 * 20, 0, false, false, true))
                                }
                            }
                        }
                    }
                    scheduleProximity()
                }
            }

            fun scheduleCleanup() {
                game.scheduler.schedule(20.Ticks) {
                    if (game.closed) return@schedule
                    val now = System.currentTimeMillis()
                    traps.removeIf { now >= it.expiresAt }
                    if (traps.isNotEmpty() && game.level.players().none { isHunter(it, game) }) {
                        traps.clear()
                    }
                    scheduleCleanup()
                }
            }

            fun scheduleBeams() {
                game.scheduler.schedule(5.Ticks) {
                    if (game.closed) return@schedule
                    if (traps.isNotEmpty()) {
                        val r = getDefaultInt(game, "particle.color.red", 255) and 0xFF
                        val g = getDefaultInt(game, "particle.color.green", 140) and 0xFF
                        val b = getDefaultInt(game, "particle.color.blue", 0) and 0xFF
                        val colorInt = (r shl 16) or (g shl 8) or b
                        val dust = DustParticleOptions(colorInt, getDefaultDouble(game, "particle.size", 1.2).toFloat())

                        for ((position) in traps) {
                            var dy = 0.0
                            while (dy <= 3.5) {
                                game.level.sendParticles(
                                    dust,
                                    position.x,
                                    position.y + 0.10 + dy,
                                    position.z,
                                    4,
                                    0.02,
                                    0.02,
                                    0.02,
                                    0.0
                                )
                                dy += 0.25
                            }
                        }
                    }
                    scheduleBeams()
                }
            }

            scheduleProximity()
            scheduleCleanup()
            scheduleBeams()
        }

        game.events.register<AbilityEvent> { event ->
            if (event.game != game || event.expectedAbility != id) return@register
            ensureScanners()

            val seeker = event.player
            val condition = game.hud.getOrCreatePlayer(seeker.uuid, "${id}_ability") {
                TimedHudCondition(hudProvider = { "" })
            }
            if (!condition.isAvailable) return@register

            val cooldown = getDefaultInt(game, "cooldown", 60)
            val lifetimeSeconds = getDefaultInt(game, "lifetime", 130)

            condition.hudProvider = { tc ->
                val secs = (tc.duration / 20L) + 1L
                if (tc.duration <= 0L) {
                    "<gold>⚓ <green>Ready!</green></gold>"
                } else {
                    "<gold>⚓ <red>${secs}s</red></gold>"
                }
            }
            condition.duration = cooldown * 20L

            val base = Vec3(
                seeker.blockX + 0.5,
                seeker.blockY + 0.01,
                seeker.blockZ + 0.5
            )
            traps.add(Trap(base, seeker.uuid, System.currentTimeMillis() + lifetimeSeconds * 1000L))
            seeker.sendSystemMessage(
                FormattingUtil.translateFor(
                    seeker,
                    "ability.foundyou.trap.placed",
                    FormattingUtil.unparsed("lifetime", lifetimeSeconds)
                )
            )
        }

        game.events.register<PlayerLeaveEvent> { event ->
            game.hud.removePlayerCondition(event.player.uuid, "${id}_ability")
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            initializeAbilityCondition(event) { "<yellow>⚓ <green>Ready!</green></yellow>" }
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            val player = event.player
            game.hud.removePlayerCondition(player.uuid, "${id}_ability")
            traps.removeIf { it.owner == player.uuid }
        }
    }
}
