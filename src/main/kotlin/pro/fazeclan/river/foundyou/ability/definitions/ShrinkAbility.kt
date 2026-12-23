package pro.fazeclan.river.foundyou.ability.definitions

import net.casual.arcade.utils.TimeUtils.Ticks
import net.casual.arcade.utils.entity.teleportTo
import net.casual.arcade.utils.math.location.Location
import net.casual.arcade.utils.math.location.LocationWithLevel
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.ai.attributes.Attributes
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

class ShrinkAbility : Ability(FoundYou.id("shrink"), ItemStack(Items.ANVIL)) {

    override fun registerEvents(game: FoundYouGame) {
        game.events.register<AbilityEvent> { event ->
            if (event.game != game || event.expectedAbility != id) return@register

            val player = event.player
            val cooldown = getDefaultInt(game, "cooldown", 45) * 20L
            val maxUses = getDefaultInt(game, "uses", 2)
            val abilityDuration = getDefaultInt(game, "duration", 5)

            val condition = game.hud.getOrCreatePlayer(player.uuid, "${id}_ability") {
                TimedUseHudCondition(maxUses = maxUses, useHudProvider = { "" })
            }
            if (!condition.isAvailable) return@register

            val previousLocation = LocationWithLevel(
                Location(player.x, player.y, player.z, player.yRot, player.xRot),
                game.level
            )

            condition.duration = cooldown
            player.addEffect(MobEffectInstance(MobEffects.SPEED, abilityDuration * 20, 1, false, false, true))

            val smallScale = getDefaultDouble(game, "small_scale", 0.65)
            val scaleAttr = player.getAttribute(Attributes.SCALE)
            scaleAttr?.baseValue = smallScale
            player.refreshDimensions()

            game.scheduler.schedule((abilityDuration * 20).Ticks) {
                if (game.closed) return@schedule
                scaleAttr?.baseValue = 1.0
                player.refreshDimensions()
                if (!game.players.has(player) || player.isSpectator) return@schedule
                if (!game.level.noCollision(player, player.boundingBox)) {
                    val safeLocation = findSafeRegrowLocation(game, player, smallScale) ?: previousLocation
                    player.teleportTo(safeLocation)
                }
            }

            condition.increaseUses()
            condition.useHudProvider = { tc ->
                val secs = (tc.duration / 20L) + 1L
                when {
                    tc.uses >= tc.maxUses -> "<dark_aqua>⬇ <gray>Depleted.</gray></dark_aqua> ${buildUses(tc.maxUses, tc.uses)}"
                    tc.duration <= 0L -> "<dark_aqua>⬇ <green>Ready!</green></dark_aqua> ${buildUses(tc.maxUses, tc.uses)}"
                    else -> "<dark_aqua>⬇ <red>${secs}s</red></dark_aqua> ${buildUses(tc.maxUses, tc.uses)}"
                }
            }

            player.sendSystemMessage(
                FormattingUtil.translateFor(
                    player,
                    "ability.foundyou.shrink.activated",
                    FormattingUtil.unparsed("duration", abilityDuration),
                    FormattingUtil.unparsed("remaining", condition.maxUses - condition.uses)
                )
            )
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            val maxUses = getDefaultInt(game, "uses", 2)
            initializeAbilityUsesCondition(event, maxUses) {
                "<dark_aqua>⬇ <green>Ready!</green></dark_aqua> ${buildUses(maxUses, 0)}"
            }
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            val player = event.player
            game.hud.removePlayerCondition(player.uuid, "${id}_ability")
            player.getAttribute(Attributes.SCALE)?.baseValue = 1.0
            player.refreshDimensions()
        }
    }

    private fun findSafeRegrowLocation(
        game: FoundYouGame,
        player: ServerPlayer,
        smallScale: Double
    ): LocationWithLevel<ServerLevel>? {
        val baseBox = player.boundingBox
        val maxNudge = ((1.0 - smallScale) * 0.3 + 0.05).coerceIn(0.0, 0.28)
        if (maxNudge <= 0.0) return null

        val steps = doubleArrayOf(maxNudge * 0.35, maxNudge * 0.7, maxNudge)
        val cardinal = arrayOf(
            1.0 to 0.0,
            -1.0 to 0.0,
            0.0 to 1.0,
            0.0 to -1.0
        )
        val diagonal = arrayOf(
            1.0 to 1.0,
            1.0 to -1.0,
            -1.0 to 1.0,
            -1.0 to -1.0
        )

        for (step in steps) {
            for ([dirX, dirZ] in cardinal) {
                val dx = dirX * step
                val dz = dirZ * step
                val candidate = baseBox.move(dx, 0.0, dz)
                if (game.level.noCollision(player, candidate) && game.level.worldBorder.isWithinBounds(candidate)) {
                    return LocationWithLevel(
                        Location(player.x + dx, player.y, player.z + dz, player.yRot, player.xRot),
                        game.level
                    )
                }
            }
            for ([dirX, dirZ] in diagonal) {
                val dx = dirX * step
                val dz = dirZ * step
                val candidate = baseBox.move(dx, 0.0, dz)
                if (game.level.noCollision(player, candidate) && game.level.worldBorder.isWithinBounds(candidate)) {
                    return LocationWithLevel(
                        Location(player.x + dx, player.y, player.z + dz, player.yRot, player.xRot),
                        game.level
                    )
                }
            }
        }
        return null
    }
}
