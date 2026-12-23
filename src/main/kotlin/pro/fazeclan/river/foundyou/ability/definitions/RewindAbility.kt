package pro.fazeclan.river.foundyou.ability.definitions

import net.casual.arcade.events.server.player.PlayerLeaveEvent
import net.casual.arcade.utils.TimeUtils.Ticks
import net.casual.arcade.utils.entity.teleportTo
import net.casual.arcade.utils.math.location.Location
import net.casual.arcade.utils.math.location.LocationWithLevel
import net.casual.arcade.utils.player.sendSound
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.ability.Ability
import pro.fazeclan.river.foundyou.condition.TimedUseHudCondition
import pro.fazeclan.river.foundyou.event.AbilityEvent
import pro.fazeclan.river.foundyou.event.GameAddPlayerEvent
import pro.fazeclan.river.foundyou.event.GamePlayerDeathEvent
import pro.fazeclan.river.foundyou.event.GameRemovePlayerEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.util.FormattingUtil
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class RewindAbility : Ability(FoundYou.id("rewind"), ItemStack(Items.CLOCK)) {

    override fun registerEvents(game: FoundYouGame) {
        val activeUntil = ConcurrentHashMap<UUID, Long>()

        game.events.register<AbilityEvent> { event ->
            if (event.game != game || event.expectedAbility != id) return@register

            val player = event.player
            val cooldown = getDefaultInt(game, "cooldown", 60) * 20L
            val maxUses = getDefaultInt(game, "uses", 2)

            val condition = game.hud.getOrCreatePlayer(player.uuid, "${id}_ability") {
                TimedUseHudCondition(maxUses = maxUses, useHudProvider = { "" })
            }
            if (!condition.isAvailable) return@register

            val duration = getDefaultInt(game, "duration", 5)
            val now = System.currentTimeMillis()
            val until = activeUntil[player.uuid]
            if (until != null && until > now) {
                player.sendSystemMessage(FormattingUtil.translateFor(player, "ability.foundyou.rewind.already_active"))
                return@register
            }

            condition.duration = cooldown
            condition.increaseUses()

            activeUntil[player.uuid] = now + (duration * 1000L)

            val savedLoc = LocationWithLevel(
                Location(player.x, player.y, player.z, player.yRot, player.xRot),
                game.level
            )
            val particleX = player.x
            val particleY = player.y + 0.05
            val particleZ = player.z

            player.sendSound(SoundEvents.ENDER_EYE_LAUNCH, source = SoundSource.PLAYERS, volume = 0.8f, pitch = 1.0f)

            fun scheduleBeam() {
                game.scheduler.schedule(duration.coerceAtLeast(1).Ticks) {
                    if (game.closed) return@schedule
                    val u = activeUntil[player.uuid] ?: return@schedule
                    if (u <= System.currentTimeMillis()) return@schedule
                    var dy = 0.0
                    while (dy <= 1.25) {
                        game.level.sendParticles(ParticleTypes.OMINOUS_SPAWNING, particleX, particleY + dy, particleZ, 4, 0.02, 0.02, 0.02, 0.0)
                        dy += 0.25
                    }
                    scheduleBeam()
                }
            }
            scheduleBeam()

            game.scheduler.schedule((duration * 20).Ticks) {
                if (game.closed) return@schedule
                if (activeUntil.remove(player.uuid) != null) {
                    player.teleportTo(savedLoc)
                    player.sendSound(SoundEvents.ENDER_EYE_DEATH, source = SoundSource.PLAYERS, volume = 1.0f, pitch = 0.8f)
                }
            }

            condition.useHudProvider = { tc ->
                val secs = (tc.duration / 20L) + 1L
                when {
                    tc.uses >= tc.maxUses -> "<dark_aqua>\uD83D\uDD52 <gray>Depleted.</gray></dark_aqua> ${buildUses(tc.maxUses, tc.uses)}"
                    tc.duration <= 0L -> "<dark_aqua>\uD83D\uDD52 <green>Ready!</green></dark_aqua> ${buildUses(tc.maxUses, tc.uses)}"
                    else -> "<dark_aqua>\uD83D\uDD52 <red>${secs}s</red></dark_aqua> ${buildUses(tc.maxUses, tc.uses)}"
                }
            }

            player.sendSystemMessage(
                FormattingUtil.translateFor(
                    player,
                    "ability.foundyou.rewind.activated",
                    FormattingUtil.unparsed("duration", duration),
                    FormattingUtil.unparsed("remaining", condition.maxUses - condition.uses)
                )
            )
        }

        game.events.register<PlayerLeaveEvent> { event ->
            activeUntil.remove(event.player.uuid)
        }

        game.events.register<GamePlayerDeathEvent> { event ->
            if (event.game != game) return@register
            activeUntil.remove(event.player.uuid)
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            val maxUses = getDefaultInt(game, "uses", 2)
            initializeAbilityUsesCondition(event, maxUses) {
                "<dark_aqua>\uD83D\uDD52 <green>Ready!</green></dark_aqua> ${buildUses(maxUses, 0)}"
            }
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            activeUntil.remove(event.player.uuid)
            game.hud.removePlayerCondition(event.player.uuid, "${id}_ability")
        }
    }
}
