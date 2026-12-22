package pro.fazeclan.river.foundyou.util

import net.casual.arcade.events.GlobalEventHandler
import net.casual.arcade.minigame.utils.MinigameUtils.getMinigame
import net.casual.arcade.utils.entity.teleportTo
import net.casual.arcade.utils.math.location.LocationWithLevel
import net.casual.arcade.utils.player.resetHealth
import net.casual.arcade.utils.player.resetHunger
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.level.GameType
import pro.fazeclan.river.foundyou.event.GameRemovePlayerEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.game.GameValues
import pro.fazeclan.river.foundyou.role.Faction
import pro.fazeclan.river.foundyou.role.Role

object RoleUtil {

    fun assignRole(game: FoundYouGame, player: ServerPlayer, role: Role) {
        game.values.setValue("${player.uuid}_role", role)
        resetPlayer(player, GameType.ADVENTURE)
        player.addEffect(
            MobEffectInstance(
                MobEffects.WATER_BREATHING,
                MobEffectInstance.INFINITE_DURATION,
                0,
                true,
                false,
                true
            )
        )
        InventoryNbtUtil.applyInventorySnbt(player, role.items)
    }

    fun assignRole(game: FoundYouGame, player: ServerPlayer, role: Role, teleport: LocationWithLevel<ServerLevel>) {
        assignRole(game, player, role)
        player.teleportTo(teleport)
    }

    fun resetPlayer(player: ServerPlayer, gameMode: GameType) {
        player.setGameMode(gameMode)
        player.inventory.clearContent()
        player.removeAllEffects()
        player.resetHealth()
        player.resetHunger()
        player.clearFire()
        player.setGlowingTag(false)
    }

    fun removeRoles(game: FoundYouGame, player: ServerPlayer) {
        val role = game.values.getValue<Role>("${player.uuid}_role")
        if (role != null) {
            game.values.remove("${player.uuid}_role")
            GlobalEventHandler.Server.broadcast(GameRemovePlayerEvent(game, player, role))
        }
    }

    fun removeRoles(player: ServerPlayer) {
        val game = getGame(player) ?: return
        removeRoles(game, player)
    }

    fun getGame(player: ServerPlayer): FoundYouGame? {
        return player.getMinigame() as? FoundYouGame
    }

    fun isRole(player: ServerPlayer, role: Role, values: GameValues): Boolean = role == getRole(player, values)

    fun isRole(player: ServerPlayer, role: Role): Boolean = role == getRole(player)

    fun getRole(player: ServerPlayer, values: GameValues): Role? = values.getValue("${player.uuid}_role")

    fun getRole(player: ServerPlayer): Role? {
        val game = getGame(player) ?: return null
        return getRole(player, game.values)
    }

    fun getFaction(player: ServerPlayer, values: GameValues): Faction? = getRole(player, values)?.faction

    fun getFaction(player: ServerPlayer): Faction? = getRole(player)?.faction

    fun isSameFaction(p1: ServerPlayer, p2: ServerPlayer, values: GameValues): Boolean {
        val f1 = getFaction(p1, values)
        val f2 = getFaction(p2, values)
        return f1 != null && f1 == f2
    }

    fun isSameFaction(p1: ServerPlayer, p2: ServerPlayer): Boolean {
        val f1 = getFaction(p1)
        val f2 = getFaction(p2)
        return f1 != null && f1 == f2
    }

    fun isAlive(player: ServerPlayer): Boolean {
        return !player.isSpectator && !player.isCreative
    }
}
