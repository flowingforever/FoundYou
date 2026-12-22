package pro.fazeclan.river.foundyou.util

import net.casual.arcade.virtual.entity.utils.EntityDataAccessors
import net.casual.arcade.virtual.entity.utils.EntityDataSharedFlags
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.scores.PlayerTeam
import net.minecraft.world.scores.Scoreboard
import net.minecraft.world.scores.Team
import net.minecraft.world.scores.TeamColor
import java.util.Optional

object GlowUtil {

    private val dummyScoreboard = Scoreboard()

    fun setGlowOfPlayerToWorld(level: ServerLevel, target: ServerPlayer, color: TeamColor) {
        for (viewer in level.players()) {
            setGlowOfPlayer(target, viewer, color)
        }
    }

    fun removeGlowOfPlayerToWorld(level: ServerLevel, target: ServerPlayer) {
        for (viewer in level.players()) {
            removeGlowOfPlayer(target, viewer)
        }
    }

    fun setGlowOfPlayer(target: ServerPlayer, viewer: ServerPlayer, color: TeamColor) {
        val team = PlayerTeam(dummyScoreboard, "fy_${target.scoreboardName}")
        team.nameTagVisibility = Team.Visibility.NEVER
        team.collisionRule = Team.CollisionRule.NEVER
        team.color = Optional.of(color)
        team.players.add(target.scoreboardName)

        viewer.connection.send(ClientboundSetPlayerTeamPacket.createAddOrModifyPacket(team, true))
    }

    fun removeGlowOfPlayer(target: ServerPlayer, viewer: ServerPlayer) {
        val team = PlayerTeam(dummyScoreboard, "fy_${target.scoreboardName}")
        viewer.connection.send(ClientboundSetPlayerTeamPacket.createRemovePacket(team))
    }

    fun setGlowing(entity: Entity, viewer: ServerPlayer, glowing: Boolean) {
        val currentFlags = entity.entityData.get(EntityDataAccessors.SHARED_FLAGS)
        val newFlags = if (glowing) {
            (currentFlags.toInt() or EntityDataSharedFlags.GLOWING).toByte()
        } else {
            (currentFlags.toInt() and EntityDataSharedFlags.GLOWING.inv()).toByte()
        }
        val packet = ClientboundSetEntityDataPacket(
            entity.id,
            listOf(SynchedEntityData.DataValue.create(EntityDataAccessors.SHARED_FLAGS, newFlags))
        )
        viewer.connection.send(packet)
    }
}
