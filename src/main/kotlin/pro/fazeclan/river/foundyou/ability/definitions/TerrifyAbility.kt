package pro.fazeclan.river.foundyou.ability.definitions

import net.casual.arcade.utils.TimeUtils.Ticks
import net.minecraft.server.level.ServerPlayer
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
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class TerrifyAbility : Ability(FoundYou.id("terrify"), ItemStack(Items.SCULK_SHRIEKER)) {

    override fun registerEvents(game: FoundYouGame) {
        val activeUsers = ConcurrentHashMap.newKeySet<UUID>()

        fun tickAura(user: ServerPlayer) {
            if (!hasAbility(user, game)) return
            val auraRadiusSq = getDefaultDouble(game, "aura_radius", 5.0).let { it * it }
            val auraDarknessTicks = getDefaultInt(game, "aura_darkness", 2) * 20

            for (target in game.level.players()) {
                if (isHunter(target, game)) continue
                if (user.distanceToSqr(target) <= auraRadiusSq) {
                    target.addEffect(MobEffectInstance(MobEffects.DARKNESS, auraDarknessTicks, 0, false, true, true))
                }
            }
        }

        fun scheduleAura(user: ServerPlayer) {
            game.scheduler.schedule(20.Ticks) {
                if (game.closed || !activeUsers.contains(user.uuid)) return@schedule
                tickAura(user)
                scheduleAura(user)
            }
        }

        game.events.register<AbilityEvent> { event ->
            if (event.game != game || event.expectedAbility != id) return@register

            val player = event.player
            val condition = game.hud.getOrCreatePlayer(player.uuid, "${id}_ability") {
                TimedHudCondition(hudProvider = { "" })
            }
            if (!condition.isAvailable) return@register

            val cooldown = getDefaultInt(game, "cooldown", 75)
            condition.hudProvider = { tc ->
                val secs = (tc.duration / 20L) + 1L
                if (tc.duration <= 0L) {
                    "<green>☽ <green>Ready!</green></green>"
                } else {
                    "<green>☽ <red>${secs}s</red></green>"
                }
            }
            condition.duration = cooldown * 20L

            val glowTicks = getDefaultInt(game, "glow", 3) * 20
            val darkAllTicks = getDefaultInt(game, "darkness", 5) * 20
            val speedTicks = getDefaultInt(game, "speed", 10) * 20

            for (victim in game.level.players()) {
                victim.addEffect(MobEffectInstance(MobEffects.DARKNESS, darkAllTicks, 0, false, false, true))
                if (isRunner(victim, game)) {
                    victim.addEffect(MobEffectInstance(MobEffects.GLOWING, glowTicks, 0, false, false, true))
                }
            }

            player.addEffect(MobEffectInstance(MobEffects.SPEED, speedTicks, 0, false, false, true))
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            activeUsers.add(event.player.uuid)
            scheduleAura(event.player)
            initializeAbilityCondition(event) { "<green>☽ <green>Ready!</green></green>" }
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            activeUsers.remove(event.player.uuid)
            game.hud.removePlayerCondition(event.player.uuid, "${id}_ability")
        }
    }
}
