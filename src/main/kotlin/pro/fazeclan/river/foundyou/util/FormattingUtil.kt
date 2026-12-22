package pro.fazeclan.river.foundyou.util

import net.casual.arcade.events.GlobalEventHandler
import net.casual.arcade.events.server.ServerStartEvent
import net.casual.arcade.events.server.ServerStopEvent
import net.casual.arcade.events.utils.register
import net.kyori.adventure.platform.modcommon.MinecraftAudiences
import net.kyori.adventure.platform.modcommon.MinecraftServerAudiences
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
import net.minecraft.core.RegistryAccess
import net.minecraft.network.chat.MutableComponent
import net.minecraft.server.level.ServerPlayer
import xyz.nucleoid.server.translations.api.Localization
import xyz.nucleoid.server.translations.api.LocalizationTarget
import net.kyori.adventure.text.Component as AdventureComponent

object FormattingUtil {

    private val miniMessage: MiniMessage = MiniMessage.miniMessage()

    @Volatile
    private var serverAudiences: MinecraftServerAudiences? = null

    private val fallbackSerializer = MinecraftAudiences.nonWrappingSerializer { RegistryAccess.EMPTY }

    fun register() {
        GlobalEventHandler.Server.register<ServerStartEvent> { event ->
            serverAudiences = MinecraftServerAudiences.of(event.server)
        }
        GlobalEventHandler.Server.register<ServerStopEvent> {
            serverAudiences = null
        }
    }

    fun rawLang(key: String, player: ServerPlayer? = null): String {
        val raw = if (player != null) {
            Localization.raw(key, player)
        } else {
            Localization.raw(key, LocalizationTarget.ofSystem())
        }
        return raw ?: key
    }

    fun parseAdventure(input: String, vararg resolvers: TagResolver): AdventureComponent {
        return if (resolvers.isEmpty()) {
            miniMessage.deserialize(input)
        } else {
            miniMessage.deserialize(input, TagResolver.resolver(*resolvers))
        }
    }

    fun toNative(component: AdventureComponent): MutableComponent {
        val native = serverAudiences?.asNative(component)
            ?: fallbackSerializer.serialize(component)
        return native.copy()
    }

    fun parse(input: String, vararg resolvers: TagResolver): MutableComponent {
        return toNative(parseAdventure(input, *resolvers))
    }

    fun translate(key: String, vararg resolvers: TagResolver): MutableComponent {
        return parse(rawLang(key), *resolvers)
    }

    fun translateFor(player: ServerPlayer?, key: String, vararg resolvers: TagResolver): MutableComponent {
        return parse(rawLang(key, player), *resolvers)
    }

    fun parsed(name: String, value: String): TagResolver = Placeholder.parsed(name, value)

    fun unparsed(name: String, value: Any): TagResolver = Placeholder.unparsed(name, value.toString())
}
