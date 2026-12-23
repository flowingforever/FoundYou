package pro.fazeclan.river.foundyou.ability.definitions

import net.casual.arcade.events.server.player.PlayerDamageEvent
import net.casual.arcade.utils.TimeUtils.Ticks
import net.casual.arcade.utils.player.sendSound
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.ability.Ability
import pro.fazeclan.river.foundyou.condition.TimedUseHudCondition
import pro.fazeclan.river.foundyou.event.AbilityEvent
import pro.fazeclan.river.foundyou.event.GameAddPlayerEvent
import pro.fazeclan.river.foundyou.event.GameRemovePlayerEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.util.FormattingUtil
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class ParryAbility : Ability(FoundYou.id("parry"), ItemStack(Items.SHIELD)) {

    override fun registerEvents(game: FoundYouGame) {
        val activeUntil = ConcurrentHashMap<UUID, Long>()

        fun scheduleParticles(player: ServerPlayer) {
            game.scheduler.schedule(5.Ticks) {
                if (game.closed) return@schedule
                val until = activeUntil[player.uuid] ?: return@schedule
                if (until <= System.currentTimeMillis()) return@schedule
                game.level.sendParticles(
                    ParticleTypes.ENCHANTED_HIT,
                    player.x,
                    player.y + 1.0,
                    player.z,
                    15,
                    0.5,
                    0.8,
                    0.5,
                    0.05
                )
                scheduleParticles(player)
            }
        }

        game.events.register<AbilityEvent> { event ->
            if (event.game != game || event.expectedAbility != id) return@register

            val player = event.player
            val maxUses = getDefaultInt(game, "uses", 2)
            val condition = game.hud.getOrCreatePlayer(player.uuid, "${id}_ability") {
                TimedUseHudCondition(maxUses = maxUses, useHudProvider = { "" })
            }
            if (!condition.isAvailable) return@register

            val now = System.currentTimeMillis()
            val until = activeUntil[player.uuid]
            if (until != null && until > now) {
                player.sendSystemMessage(FormattingUtil.translateFor(player, "ability.foundyou.parry.already_active"))
                return@register
            }

            val cooldown = getDefaultInt(game, "cooldown", 35)
            val window = getDefaultInt(game, "active_window", 3)
            activeUntil[player.uuid] = now + (window * 1000L)

            condition.useHudProvider = { tc ->
                val secs = (tc.duration / 20L) + 1L
                when {
                    tc.uses >= tc.maxUses -> "<green>\uD83D\uDEE1 <gray>Depleted.</gray></green> ${buildUses(tc.maxUses, tc.uses)}"
                    tc.duration <= 0L -> "<green>\uD83D\uDEE1 <green>Ready!</green></green> ${buildUses(tc.maxUses, tc.uses)}"
                    else -> "<green>\uD83D\uDEE1 <red>${secs}s</red></green> ${buildUses(tc.maxUses, tc.uses)}"
                }
            }
            condition.duration = (cooldown + window) * 20L
            condition.increaseUses()

            player.addEffect(MobEffectInstance(MobEffects.GLOWING, window * 20, 0, false, false, true))
            player.sendSystemMessage(
                FormattingUtil.translateFor(
                    player,
                    "ability.foundyou.parry.primed",
                    FormattingUtil.unparsed("window", window)
                )
            )

            val windowSound = resolveSound(getDefaultString(game, "sound.window", "minecraft:entity.villager.work_toolsmith"), SoundEvents.VILLAGER_WORK_TOOLSMITH)
            game.level.playSound(null, player.x, player.y, player.z, windowSound, SoundSource.PLAYERS, 2.0f, 1.5f)

            scheduleParticles(player)

            game.scheduler.schedule((window * 20).Ticks) {
                if (game.closed) return@schedule
                if (activeUntil.remove(player.uuid) != null) {
                    player.removeEffect(MobEffects.GLOWING)
                    player.addEffect(MobEffectInstance(MobEffects.SLOWNESS, 5 * 20, 2, false, true, true))
                    val missSound = resolveSound(getDefaultString(game, "sound.miss", "minecraft:entity.player.big_fall"), SoundEvents.PLAYER_BIG_FALL)
                    player.sendSound(missSound, source = SoundSource.PLAYERS, volume = 1.0f, pitch = 1.0f)
                    player.sendSystemMessage(FormattingUtil.translateFor(player, "ability.foundyou.parry.failed"))
                }
            }
        }

        game.events.register<PlayerDamageEvent>(priority = 40) { event ->
            val defender = event.player
            val until = activeUntil[defender.uuid] ?: return@register
            if (until <= System.currentTimeMillis()) return@register

            val attacker = event.source.entity as? ServerPlayer ?: return@register

            activeUntil.remove(defender.uuid)
            event.cancel()

            defender.setGlowingTag(false)
            defender.removeEffect(MobEffects.GLOWING)

            attacker.addEffect(MobEffectInstance(MobEffects.BLINDNESS, 2 * 20, 0, false, false, true))
            attacker.addEffect(MobEffectInstance(MobEffects.SLOWNESS, 3 * 20, 4, false, false, true))
            attacker.addEffect(MobEffectInstance(MobEffects.WEAKNESS, 2 * 20, 4, false, false, true))

            val defSound = resolveSound(getDefaultString(game, "sound.hit.defender", "minecraft:block.anvil.land"), SoundEvents.ANVIL_LAND)
            val atkSound = resolveSound(getDefaultString(game, "sound.hit.attacker", "minecraft:block.amethyst_block.break"), SoundEvents.ANVIL_LAND)
            defender.sendSound(defSound, source = SoundSource.PLAYERS, volume = 1.0f, pitch = 2.0f)
            attacker.sendSound(atkSound, source = SoundSource.PLAYERS, volume = 1.0f, pitch = 0.2f)

            defender.sendSystemMessage(FormattingUtil.translateFor(defender, "ability.foundyou.parry.defender"))
            attacker.sendSystemMessage(FormattingUtil.translateFor(attacker, "ability.foundyou.parry.attacker"))
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            val maxUses = getDefaultInt(game, "uses", 2)
            initializeAbilityUsesCondition(event, maxUses) {
                "<green>\uD83D\uDEE1 <green>Ready!</green></green> ${buildUses(maxUses, 0)}"
            }
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            activeUntil.remove(event.player.uuid)
            game.hud.removePlayerCondition(event.player.uuid, "${id}_ability")
        }
    }

    private fun resolveSound(idStr: String, fallback: SoundEvent): SoundEvent {
        val parsed = Identifier.tryParse(idStr) ?: return fallback
        return BuiltInRegistries.SOUND_EVENT.getOptional(parsed).orElse(fallback)
    }
}
