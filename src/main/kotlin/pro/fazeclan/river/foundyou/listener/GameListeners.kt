package pro.fazeclan.river.foundyou.listener

import net.casual.arcade.events.GlobalEventHandler
import net.casual.arcade.events.server.player.PlayerBlockInteractionEvent
import net.casual.arcade.events.server.player.PlayerChatEvent
import net.casual.arcade.events.server.player.PlayerDamageEvent
import net.casual.arcade.events.server.player.PlayerJoinEvent
import net.casual.arcade.events.utils.register
import net.casual.arcade.utils.entity.teleportTo
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionResult
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.level.block.Blocks
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.event.GamePlayerEliminationEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.util.GameFunctions
import pro.fazeclan.river.foundyou.util.RoleUtil

object GameListeners {

    fun registerGlobal() {
        GlobalEventHandler.Server.register<PlayerJoinEvent> { event ->
            val player = event.player
            if (RoleUtil.getGame(player) != null) return@register
            player.entityTags().removeIf { it.startsWith("foundyoufaction") }
        }
    }

    fun register(game: FoundYouGame) {
        // Restrict chat to players in game
        game.events.register<PlayerChatEvent> { event ->
            if (!game.settings.canCrossChat) {
                event.addFilter { game.players.has(it) }
            }
        }

        // Cancel fall damage
        game.events.register<PlayerDamageEvent> { event ->
            if (event.source.`is`(DamageTypes.FALL)) {
                event.cancel()
            }
        }

        // Prevent interacting with chiseled bookshelves, decorated pots, and shelves
        game.events.register<PlayerBlockInteractionEvent> { event ->
            val block = event.player.level().getBlockState(event.result.blockPos).block
            if (block == Blocks.CHISELED_BOOKSHELF ||
                block == Blocks.DECORATED_POT ||
                BuiltInRegistries.BLOCK.getKey(block).path.contains("shelf")
            ) {
                event.cancel(InteractionResult.FAIL)
            }
        }

        // Friendly fire check
        game.events.register<PlayerDamageEvent>(priority = 50) { event ->
            val victim = event.player
            val attacker = event.source.entity as? ServerPlayer ?: return@register
            if (!RoleUtil.isSameFaction(victim, attacker, game.values)) return@register
            if (FoundYou.config.getBoolean("friendly-fire", true)) return@register
            event.cancel()
        }

        // Elimination on lethal damage
        game.events.register<PlayerDamageEvent>(priority = 100, phase = PlayerDamageEvent.PHASE_POST) { event ->
            if (event.isCancelled()) return@register
            val player = event.player
            if (event.amount < player.health) return@register

            if (!RoleUtil.isAlive(player)) {
                player.teleportTo(game.runnerSpawn())
                event.cancel()
                return@register
            }

            GameFunctions.eliminatePlayer(game, player)
            val maxHealth = player.getAttribute(Attributes.MAX_HEALTH)?.value?.toFloat() ?: 20.0f
            player.health = maxHealth
            event.amount = 0.0f
            event.cancel()

            val attacker = event.source.entity as? ServerPlayer ?: return@register
            val role = RoleUtil.getRole(player, game.values) ?: return@register
            val attackerRole = RoleUtil.getRole(attacker, game.values) ?: return@register
            GlobalEventHandler.Server.broadcast(
                GamePlayerEliminationEvent(game, player, role, attacker, attackerRole)
            )
        }
    }
}
