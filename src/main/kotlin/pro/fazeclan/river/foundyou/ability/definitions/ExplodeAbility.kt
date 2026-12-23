package pro.fazeclan.river.foundyou.ability.definitions

import net.casual.arcade.utils.TimeUtils.Ticks
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.phys.Vec3
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.ability.Ability
import pro.fazeclan.river.foundyou.condition.SwitchHudCondition
import pro.fazeclan.river.foundyou.event.AbilityEvent
import pro.fazeclan.river.foundyou.event.GameAddPlayerEvent
import pro.fazeclan.river.foundyou.event.GamePlayerDeathEvent
import pro.fazeclan.river.foundyou.event.GameRemovePlayerEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.util.FormattingUtil
import pro.fazeclan.river.foundyou.util.GameFunctions
import pro.fazeclan.river.foundyou.util.RoleUtil

class ExplodeAbility : Ability(FoundYou.id("explode"),
    ItemStack(Items.DYED_CANDLE.red)
) {

    override fun registerEvents(game: FoundYouGame) {
        game.events.register<AbilityEvent> { event ->
            if (event.game != game || event.expectedAbility != id) return@register
            val player = event.player

            val condition = game.hud.getOrCreatePlayer(player.uuid, "${id}_ability") {
                SwitchHudCondition(initialAvailable = false, hudProvider = { "" })
            }
            if (!condition.isAvailable) return@register
            condition.isAvailable = false

            handleExplosionBuildup(game, player)
            player.sendSystemMessage(FormattingUtil.translateFor(player, "ability.foundyou.explode.activated"))
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            initializeAbilitySwitchCondition(event) { sc ->
                if (sc.isAvailable) {
                    "<red><sprite:blocks:block/tnt_side> Explode!</red>"
                } else {
                    "<red><sprite:blocks:block/tnt_side> <gray>Exploded.</gray></red>"
                }
            }
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            game.hud.removePlayerCondition(event.player.uuid, "${id}_ability")
        }

        game.events.register<GamePlayerDeathEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            handleExplosion(game, event.player)
        }
    }

    private fun handleExplosionBuildup(game: FoundYouGame, player: ServerPlayer) {
        val deathPos = player.position()
        val delay = getDefaultInt("delay", 5)

        fun scheduleBeep(step: Int) {
            if (game.closed) return
            game.level.playSound(
                null,
                deathPos.x,
                deathPos.y,
                deathPos.z,
                SoundEvents.NOTE_BLOCK_BIT.value(),
                SoundSource.PLAYERS,
                1.0f,
                2.0f
            )
            if (step >= delay) {
                handleExplosion(game, player)
                GameFunctions.eliminatePlayer(game, player)
            } else {
                game.scheduler.schedule(2.Ticks) {
                    scheduleBeep(step + 1)
                }
            }
        }

        scheduleBeep(1)
    }

    private fun handleExplosion(game: FoundYouGame, player: ServerPlayer) {
        val pos = player.position()
        game.level.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0)
        game.level.playSound(
            null,
            pos.x,
            pos.y,
            pos.z,
            SoundEvents.GENERIC_EXPLODE.value(),
            SoundSource.PLAYERS,
            1.0f,
            0.7f
        )

        val radius = getDefaultDouble("radius", 5.0)
        val radiusSq = radius * radius
        val damage = getDefaultDouble("damage", 10.0).toFloat()
        val velocityMultiplier = getDefaultDouble("velocity-multiplier", 1.1)

        for (nearby in game.level.players()) {
            if (nearby == player) continue
            if (!RoleUtil.isAlive(nearby)) continue
            if (nearby.position().distanceToSqr(pos) > radiusSq) continue

            val dist = pos.distanceTo(nearby.position())
            val distanceMultiplier = (radius - dist) * velocityMultiplier
            var push = nearby.position().subtract(pos)
            push = if (push.lengthSqr() > 0.0) push.normalize() else Vec3(0.0, 1.0, 0.0)
            push = push.add(0.0, 0.2, 0.0).scale(distanceMultiplier)

            nearby.hurtServer(game.level, game.level.damageSources().playerAttack(player), damage)
            nearby.deltaMovement = push
            nearby.syncVelocity = true
        }
    }
}
