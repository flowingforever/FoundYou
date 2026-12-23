package pro.fazeclan.river.foundyou.ability.definitions

import net.casual.arcade.utils.TimeUtils.Ticks
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.GameType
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

class NoisemakerAbility : Ability(FoundYou.id("noise"), ItemStack(Items.GOAT_HORN)) {

    override fun registerEvents(game: FoundYouGame) {
        val activeRingers = ConcurrentHashMap.newKeySet<UUID>()

        fun scheduleRing(player: ServerPlayer, delayTicks: Int, periodTicks: Int) {
            game.scheduler.schedule(delayTicks.Ticks) {
                if (game.closed || !activeRingers.contains(player.uuid)) return@schedule
                if (hasAbility(player, game) && player.gameMode.gameModeForPlayer == GameType.ADVENTURE) {
                    game.level.playSound(null, player.x, player.y, player.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 2.0f, 1.0f)
                }
                scheduleRing(player, periodTicks, periodTicks)
            }
        }

        game.events.register<AbilityEvent> { event ->
            if (event.game != game || event.expectedAbility != id) return@register

            val player = event.player
            val condition = game.hud.getOrCreatePlayer(player.uuid, "${id}_ability") {
                TimedHudCondition(hudProvider = { "" })
            }
            if (!condition.isAvailable) return@register

            val cooldown = getDefaultInt(game, "cooldown", 45)
            condition.hudProvider = { tc ->
                val secs = (tc.duration / 20L) + 1L
                if (tc.duration <= 0L) {
                    "<gold>\uD83D\uDD14 <green>Ready!</green></gold>"
                } else {
                    "<gold>\uD83D\uDD14 <red>${secs}s</red></gold>"
                }
            }
            condition.duration = cooldown * 20L

            game.level.playSound(null, player.x, player.y, player.z, SoundEvents.GOAT_HORN_SOUND_VARIANTS[5].value(), SoundSource.PLAYERS, 10.0f, 1.0f)

            val radiusSq = 7.5 * 7.5
            val blindDuration = getDefaultInt(game, "blindness_duration", 5) * 20
            for (victim in game.level.players()) {
                if (victim == player) continue
                if (!RoleUtil.isAlive(victim)) continue
                if (RoleUtil.isSameFaction(victim, player, game.values)) continue
                if (victim.distanceToSqr(player) > radiusSq) continue

                victim.addEffect(MobEffectInstance(MobEffects.BLINDNESS, blindDuration, 0, false, false, true))
            }

            val duration = getDefaultInt(game, "speed_regen_duration", 8)
            player.addEffect(MobEffectInstance(MobEffects.SPEED, duration * 20, 0, false, false, true))
            player.addEffect(MobEffectInstance(MobEffects.REGENERATION, duration * 20, 0, false, false, true))

            player.sendSystemMessage(
                FormattingUtil.translateFor(
                    player,
                    "ability.foundyou.noise.activated",
                    FormattingUtil.unparsed("duration", duration)
                )
            )
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            val player = event.player
            val period = getDefaultInt(game, "period", 10) * 20
            activeRingers.add(player.uuid)
            scheduleRing(player, 20, period)

            initializeAbilityCondition(event) { "<gold>\uD83D\uDD14 <green>Ready!</green></gold>" }
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            activeRingers.remove(event.player.uuid)
            game.hud.removePlayerCondition(event.player.uuid, "${id}_ability")
        }
    }
}
