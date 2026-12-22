package pro.fazeclan.river.foundyou.util

import net.casual.arcade.events.GlobalEventHandler
import net.casual.arcade.utils.math.location.LocationWithLevel
import net.casual.arcade.utils.player.sendTitle
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.level.GameType
import net.minecraft.world.scores.TeamColor
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.condition.TimedHudCondition
import pro.fazeclan.river.foundyou.event.GameAddPlayerEvent
import pro.fazeclan.river.foundyou.event.GamePlayerDeathEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.role.Faction
import pro.fazeclan.river.foundyou.role.Role

object GameFunctions {

    fun eliminatePlayer(game: FoundYouGame, player: ServerPlayer) {
        val role = RoleUtil.getRole(player, game.values)
        if (role != null) {
            GlobalEventHandler.Server.broadcast(GamePlayerDeathEvent(game, player, role))
        }
        player.setGameMode(GameType.SPECTATOR)
        game.level.playSound(
            null,
            player.x,
            player.y,
            player.z,
            SoundEvents.BEACON_DEACTIVATE,
            SoundSource.PLAYERS,
            2.0f,
            0.5f
        )

        // add more time when player dies
        val additionalTime = game.mapData.additionalTime.toLong()
        addGameTime(game, additionalTime)

        FoundYou.voicechat?.addSpectator(game, player)
    }

    fun addPlayer(
        game: FoundYouGame,
        player: ServerPlayer,
        role: Role,
        location: LocationWithLevel<ServerLevel>
    ) {
        player.entityTags().removeIf { it.startsWith("foundyoufaction") }
        RoleUtil.removeRoles(game, player)
        RoleUtil.assignRole(game, player, role, location)

        val color: TeamColor
        if (role.faction == Faction.HUNTERS) {
            color = TeamColor.RED
            player.sendTitle(
                FormattingUtil.translateFor(player, "foundyou.game.role.hunter.title"),
                FormattingUtil.translateFor(player, "foundyou.game.role.hunter.subtitle")
            )
            player.addTag("foundyoufaction_hunters")
            FoundYou.voicechat?.addHunter(game, player)
        } else {
            color = TeamColor.GREEN
            player.sendTitle(
                FormattingUtil.translateFor(player, "foundyou.game.role.runner.title"),
                FormattingUtil.translateFor(player, "foundyou.game.role.runner.subtitle")
            )
            player.addTag("foundyoufaction_runners")
        }

        player.foodData.setSaturation(0f)
        GlowUtil.setGlowOfPlayerToWorld(game.level, player, color)

        GlobalEventHandler.Server.broadcast(GameAddPlayerEvent(game, player, role))
    }

    fun removePlayer(game: FoundYouGame, player: ServerPlayer) {
        RoleUtil.removeRoles(game, player)
        GlowUtil.removeGlowOfPlayerToWorld(game.level, player)
        player.entityTags().removeIf { it.startsWith("foundyoufaction") }
        game.hud.clearPlayer(player.uuid)
        FoundYou.voicechat?.removePlayer(player)
    }

    fun addGameTime(game: FoundYouGame, ticks: Long) {
        val values = game.values
        val max = values.getValue("max_game_length", -1L)
        val currentLength = values.getValue("game_length", 900L)
        var newTime = currentLength + ticks
        if (max != -1L) {
            newTime = minOf(newTime, max)
        }
        val delta = newTime - currentLength
        values.setValue("game_length", newTime)

        val condition = game.hud.getOrCreateWorld("game_${game.uuid}") {
            TimedHudCondition(
                hudProvider = { tc -> "<red><b>${TimeUtil.ticksIntoReadableFormat(tc.duration)}</b></red>" },
                priority = 10
            )
        }
        condition.duration += delta
    }
}
