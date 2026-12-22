package pro.fazeclan.river.foundyou.compat

import de.maxhenkel.voicechat.api.Group
import de.maxhenkel.voicechat.api.VoicechatPlugin
import de.maxhenkel.voicechat.api.VoicechatServerApi
import de.maxhenkel.voicechat.api.events.EventRegistration
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.effect.MobEffects
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.game.FoundYouGame
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class FYVoicechatPlugin : VoicechatPlugin, VoicechatBridge {

    private var serverApi: VoicechatServerApi? = null
    private val hunterGroups = ConcurrentHashMap<UUID, Group>()
    private val spectatorGroups = ConcurrentHashMap<UUID, Group>()

    init {
        FoundYou.voicechat = this
    }

    override fun getPluginId(): String = "found_you_voicechat"

    override fun registerEvents(registration: EventRegistration) {
        registration.registerEvent(VoicechatServerStartedEvent::class.java) { event ->
            serverApi = event.voicechat
        }
        registration.registerEvent(MicrophonePacketEvent::class.java) { event ->
            val sender = event.senderConnection?.player?.player as? ServerPlayer ?: return@registerEvent
            if (sender.hasEffect(MobEffects.UNLUCK)) {
                event.cancel()
            }
        }
    }

    override fun addHunter(game: FoundYouGame, player: ServerPlayer) {
        val api = serverApi ?: return
        val connection = api.getConnectionOf(player.uuid) ?: return
        val group = hunterGroups.computeIfAbsent(game.uuid) {
            api.groupBuilder()
                .setHidden(true)
                .setId(UUID.randomUUID())
                .setName("Game Hunters")
                .setPersistent(false)
                .setType(Group.Type.OPEN)
                .build()
        }
        connection.group = group
    }

    override fun addSpectator(game: FoundYouGame, player: ServerPlayer) {
        val api = serverApi ?: return
        val connection = api.getConnectionOf(player.uuid) ?: return
        val group = spectatorGroups.computeIfAbsent(game.uuid) {
            api.groupBuilder()
                .setHidden(true)
                .setId(UUID.randomUUID())
                .setName("Game Spectators")
                .setPersistent(false)
                .setType(Group.Type.OPEN)
                .build()
        }
        connection.group = group
    }

    override fun removePlayer(player: ServerPlayer) {
        val api = serverApi ?: return
        val connection = api.getConnectionOf(player.uuid) ?: return
        connection.group = null
    }

    override fun clearGame(gameUuid: UUID) {
        hunterGroups.remove(gameUuid)
        spectatorGroups.remove(gameUuid)
    }
}
