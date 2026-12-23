package pro.fazeclan.river.foundyou.room

import net.casual.arcade.events.GlobalEventHandler
import net.casual.arcade.events.server.player.PlayerClientboundPacketEvent
import net.casual.arcade.events.server.player.PlayerClientboundPacketEvent.Companion.replacePacketRecursively
import net.casual.arcade.events.utils.register
import net.casual.arcade.minigame.events.MinigameAddPlayerEvent
import net.casual.arcade.minigame.events.MinigameCloseEvent
import net.casual.arcade.minigame.events.MinigameRemovePlayerEvent
import net.casual.arcade.minigame.utils.MinigameUtils.getMinigame
import net.casual.arcade.scheduler.GlobalTickedScheduler
import net.casual.arcade.utils.ClientboundPlayerInfoUpdatePacket
import net.casual.arcade.virtual.visuals.tab.VirtualPlayerList
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.GameType
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.game.decision.FoundYouDecisionMinigame
import pro.fazeclan.river.foundyou.util.GameFunctions
import pro.fazeclan.river.foundyou.util.TextUtil
import java.util.EnumSet
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object RoomManager {

    private const val INVITE_TIMEOUT_MS: Long = 60_000L

    private val roomsById = ConcurrentHashMap<UUID, Room>()
    private val roomsByHost = ConcurrentHashMap<UUID, Room>()
    private val invites = ConcurrentHashMap<UUID, ConcurrentHashMap<UUID, Long>>()
    private val hiddenFromTab = ConcurrentHashMap.newKeySet<UUID>()

    fun isInFoundYouMinigame(player: ServerPlayer): Boolean {
        val minigame = player.getMinigame()
        return minigame is FoundYouDecisionMinigame || minigame is FoundYouGame
    }

    fun registerGlobal() {
        GlobalEventHandler.Server.register<MinigameAddPlayerEvent> { event ->
            val minigame = event.minigame
            if (minigame !is FoundYouDecisionMinigame && minigame !is FoundYouGame) return@register

            val player = event.player
            if (hiddenFromTab.add(player.uuid)) {
                broadcastListedState(minigame.server, player, listed = false)
            }
        }

        GlobalEventHandler.Server.register<MinigameRemovePlayerEvent> { event ->
            val minigame = event.minigame
            val isFoundYou = minigame is FoundYouDecisionMinigame || minigame is FoundYouGame
            val room = roomsById.values.firstOrNull {
                it.decision === minigame || it.activeGame() === minigame
            }
            if (!isFoundYou && room == null) return@register

            val player = event.player
            val server = minigame.server
            GlobalTickedScheduler.Server.later {
                if (isFoundYou && !isInFoundYouMinigame(player)) {
                    if (hiddenFromTab.remove(player.uuid)) {
                        broadcastListedState(server, player, listed = true)
                    }
                }

                if (room == null || room.decision.closed) return@later

                if (!room.hasPlayer(player)) {
                    server.commands.sendCommands(player)

                    if (room.isEmpty()) {
                        room.decision.close()
                        return@later
                    }

                    if (room.hostUuid == player.uuid) {
                        val nextHost = room.allPlayers().firstOrNull()
                        if (nextHost != null) {
                            roomsByHost.remove(player.uuid, room)
                            room.hostUuid = nextHost.uuid
                            roomsByHost[nextHost.uuid] = room
                            server.commands.sendCommands(nextHost)
                            nextHost.sendSystemMessage(
                                TextUtil.formatLangFor(nextHost, "foundyou.command.room.host_transferred")
                            )
                        }
                    }
                }
            }
        }

        GlobalEventHandler.Server.register<PlayerClientboundPacketEvent> { event ->
            if (hiddenFromTab.isEmpty()) return@register
            if (VirtualPlayerList.getCurrentPlayerList(event.player) != null) return@register

            event.replacePacketRecursively { _, packet ->
                if (packet !is ClientboundPlayerInfoUpdatePacket) return@replacePacketRecursively packet
                val actions = packet.actions()
                if (Action.UPDATE_LISTED !in actions && Action.ADD_PLAYER !in actions) {
                    return@replacePacketRecursively packet
                }
                val entries = packet.entries()
                if (entries.none { it.listed && it.profileId in hiddenFromTab }) {
                    return@replacePacketRecursively packet
                }
                val updated = entries.map { entry ->
                    if (entry.listed && entry.profileId in hiddenFromTab) {
                        ClientboundPlayerInfoUpdatePacket.Entry(
                            entry.profileId,
                            entry.profile,
                            false,
                            entry.latency,
                            entry.gameMode,
                            entry.displayName,
                            entry.showHat,
                            entry.listOrder,
                            entry.chatSession
                        )
                    } else {
                        entry
                    }
                }
                ClientboundPlayerInfoUpdatePacket(EnumSet.copyOf(actions), updated)
            }
        }
    }

    private fun broadcastListedState(server: MinecraftServer, target: ServerPlayer, listed: Boolean) {
        val entry = ClientboundPlayerInfoUpdatePacket.Entry(
            target.uuid, null, listed, 0, GameType.SURVIVAL, null, true, 0, null
        )
        val packet = ClientboundPlayerInfoUpdatePacket(EnumSet.of(Action.UPDATE_LISTED), listOf(entry))
        for (viewer in server.playerList.players) {
            if (VirtualPlayerList.getCurrentPlayerList(viewer) == null) {
                viewer.connection.send(packet)
            }
        }
    }

    fun createRoom(server: MinecraftServer, host: ServerPlayer): Room {
        val decision = FoundYouDecisionMinigame(server, UUID.randomUUID())
        val room = Room(decision, host.uuid)

        roomsById[room.id] = room
        roomsByHost[host.uuid] = room

        decision.scopes.root.register<MinigameCloseEvent> {
            removeRoom(server, room)
        }

        decision.start()
        decision.players.add(host)
        server.commands.sendCommands(host)
        return room
    }

    private fun removeRoom(server: MinecraftServer, room: Room) {
        roomsById.remove(room.id)
        roomsByHost.remove(room.hostUuid, room)
        for (playerInvites in invites.values) {
            playerInvites.remove(room.id)
        }
        server.playerList.getPlayer(room.hostUuid)?.let { server.commands.sendCommands(it) }
    }

    fun disbandRoom(server: MinecraftServer, room: Room) {
        val players = room.allPlayers()
        val game = room.activeGame()

        removeRoom(server, room)

        if (!room.decision.closed) {
            room.decision.close()
        }
        if (game != null && !game.closed) {
            for (player in game.players.all.toList()) {
                GameFunctions.removePlayer(game, player)
            }
            game.close()
        }

        for (player in players) {
            server.commands.sendCommands(player)
        }
    }

    fun getRoomByHost(hostUuid: UUID): Room? {
        val room = roomsByHost[hostUuid] ?: return null
        if (room.decision.closed) {
            roomsByHost.remove(hostUuid, room)
            roomsById.remove(room.id)
            return null
        }
        return room
    }

    fun getRoomByHostName(server: MinecraftServer, hostName: String): Room? {
        val host = server.playerList.getPlayerByName(hostName) ?: return null
        return getRoomByHost(host.uuid)
    }

    fun getRoomOf(player: ServerPlayer): Room? {
        return roomsById.values.firstOrNull { !it.decision.closed && it.hasPlayer(player) }
    }

    fun isHost(player: ServerPlayer): Boolean = getRoomByHost(player.uuid) != null

    fun invite(room: Room, target: ServerPlayer) {
        val map = invites.computeIfAbsent(target.uuid) { ConcurrentHashMap() }
        map[room.id] = System.currentTimeMillis() + INVITE_TIMEOUT_MS
    }

    fun hasValidInvite(targetUuid: UUID, roomId: UUID): Boolean {
        val map = invites[targetUuid] ?: return false
        val expiresAt = map[roomId] ?: return false
        if (System.currentTimeMillis() > expiresAt) {
            map.remove(roomId)
            return false
        }
        return true
    }

    fun consumeInvite(targetUuid: UUID, roomId: UUID): Boolean {
        if (!hasValidInvite(targetUuid, roomId)) return false
        invites[targetUuid]?.remove(roomId)
        return true
    }

    fun invitedHostNamesFor(server: MinecraftServer, player: ServerPlayer): List<String> {
        val now = System.currentTimeMillis()
        val map = invites[player.uuid] ?: return emptyList()
        val names = ArrayList<String>()
        for ([roomId, expiresAt] in map) {
            if (now > expiresAt) {
                map.remove(roomId)
                continue
            }
            val room = roomsById[roomId] ?: continue
            if (room.decision.closed) continue
            val host = server.playerList.getPlayer(room.hostUuid) ?: continue
            names.add(host.scoreboardName)
        }
        return names
    }

    fun joinableHostNamesFor(server: MinecraftServer, player: ServerPlayer): List<String> {
        val names = LinkedHashSet<String>()
        for (room in roomsById.values) {
            if (room.decision.closed) continue
            if (room.settings.open || hasValidInvite(player.uuid, room.id)) {
                val host = server.playerList.getPlayer(room.hostUuid) ?: continue
                names.add(host.scoreboardName)
            }
        }
        return names.toList()
    }

    fun clear() {
        roomsById.clear()
        roomsByHost.clear()
        invites.clear()
        hiddenFromTab.clear()
    }
}
