package pro.fazeclan.river.foundyou

import net.casual.arcade.commands.utils.register
import net.casual.arcade.events.GlobalEventHandler
import net.casual.arcade.events.server.ServerRegisterCommandEvent
import net.casual.arcade.events.server.ServerStartEvent
import net.casual.arcade.events.server.ServerStopEvent
import net.casual.arcade.events.utils.register
import net.casual.arcade.guis.utils.dialog.DialogCustomActionRegistry
import net.casual.arcade.minigame.utils.MinigameRegistries
import net.casual.arcade.utils.serialization.codec.CodecProvider.Companion.register
import net.fabricmc.api.ModInitializer
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.loader.api.ModContainer
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import pro.fazeclan.river.foundyou.ability.AbilityManager
import pro.fazeclan.river.foundyou.command.FoundYouCommand
import pro.fazeclan.river.foundyou.compat.VoicechatBridge
import pro.fazeclan.river.foundyou.config.FoundYouConfig
import pro.fazeclan.river.foundyou.game.FoundYouMinigameFactory
import pro.fazeclan.river.foundyou.game.FoundYouStats
import pro.fazeclan.river.foundyou.game.decision.FoundYouDecisionMinigameFactory
import pro.fazeclan.river.foundyou.listener.GameListeners
import pro.fazeclan.river.foundyou.module.FoundYouModules
import pro.fazeclan.river.foundyou.role.RoleManager
import pro.fazeclan.river.foundyou.room.RoomManager
import pro.fazeclan.river.foundyou.util.FormattingUtil

object FoundYou : ModInitializer {

    const val MOD_ID: String = "foundyou"

    val container: ModContainer by lazy { FabricLoader.getInstance().getModContainer(MOD_ID).orElseThrow() }

    val LOGGER: Logger = LoggerFactory.getLogger(MOD_ID)

    lateinit var config: FoundYouConfig
        private set

    lateinit var roleManager: RoleManager
        private set

    lateinit var abilityManager: AbilityManager
        private set

    lateinit var dialogActions: DialogCustomActionRegistry
        private set

    @Volatile
    var server: MinecraftServer? = null
        private set

    @Volatile
    var voicechat: VoicechatBridge? = null
        internal set

    override fun onInitialize() {
        if (!FabricLoader.getInstance().isModLoaded("voicechat")) {
            LOGGER.info("Simple Voice Chat not loaded; voicechat features are disabled.")
        }
        FormattingUtil.register()
        FoundYouStats.register()

        config = FoundYouConfig("config.json")
        roleManager = RoleManager().also { it.reloadRegistry() }

        dialogActions = DialogCustomActionRegistry()
        DialogCustomActionRegistry.register(dialogActions)

        FoundYouModules.registerAll()
        FoundYouDecisionMinigameFactory.register(MinigameRegistries.MINIGAME_FACTORY)
        FoundYouMinigameFactory.register(MinigameRegistries.MINIGAME_FACTORY)

        GameListeners.registerGlobal()
        RoomManager.registerGlobal()

        GlobalEventHandler.Server.register<ServerStartEvent> { event ->
            server = event.server
            abilityManager = AbilityManager().also { it.registerAbilities() }
        }
        GlobalEventHandler.Server.register<ServerStopEvent> {
            RoomManager.clear()
            server = null
        }

        GlobalEventHandler.Server.register<ServerRegisterCommandEvent> { event ->
            event.register(FoundYouCommand)
        }
    }

    fun id(path: String): Identifier = Identifier.fromNamespaceAndPath(MOD_ID, path)
}
