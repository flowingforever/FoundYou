package pro.fazeclan.river.foundyou.module

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectSet
import net.casual.arcade.events.GlobalEventHandler
import net.casual.arcade.events.server.ServerStartEvent
import net.casual.arcade.events.utils.register
import net.casual.arcade.minigame.data.MinigameDataProvider.Companion.register
import net.casual.arcade.minigame.data.MinigameDataSet
import net.casual.arcade.minigame.utils.MinigameRegistries
import net.casual.arcade.utils.file.ReadableArchive
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import pro.fazeclan.river.foundyou.FoundYou
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name

object FoundYouModules {

    private val builtin: Path? = FoundYou.container.findPath("data/${FoundYou.MOD_ID}/maps").orElse(null)
    private val custom: Path = FabricLoader.getInstance().configDir
        .resolve(FoundYou.MOD_ID)
        .resolve("maps")

    private val modules = Object2ObjectLinkedOpenHashMap<Identifier, MinigameDataSet>()

    fun registerAll() {
        FoundYouMapData.register(MinigameRegistries.MINIGAME_DATA_PROVIDER)
        GlobalEventHandler.Server.register<ServerStartEvent>(::onServerStart)
    }

    fun get(id: Identifier): MinigameDataSet? = this.modules[id]

    fun getData(id: Identifier): FoundYouMapData? = this.modules[id]?.get(FoundYouMapData.type)

    fun allData(): List<FoundYouMapData> = this.modules.values.mapNotNull { it.get(FoundYouMapData.type) }

    fun ids(): ObjectSet<Identifier> = this.modules.keys

    fun reload(server: MinecraftServer) {
        for (module in this.modules.values) {
            try {
                module.close()
            } catch (_: Exception) {
            }
        }
        this.modules.clear()

        try {
            Files.createDirectories(this.custom)
        } catch (e: Exception) {
            FoundYou.LOGGER.warn("Failed to create custom maps directory {}: {}", this.custom, e.message)
        }

        builtin?.let { loadFromDirectory(it, server) }
        loadFromDirectory(this.custom, server)
    }

    private fun onServerStart(event: ServerStartEvent) {
        reload(event.server)
    }

    private fun loadFromDirectory(dir: Path, server: MinecraftServer) {
        if (!Files.isDirectory(dir)) return
        val entries = dir.listDirectoryEntries()
            .filter { it.name != ".DS_Store" }
            .filter { it.isDirectory() || it.extension.equals("zip", ignoreCase = true) }

        for (path in entries) {
            try {
                val archive = ReadableArchive.from(path)
                val module = MinigameDataSet.from(archive, server)
                val data = module.get(FoundYouMapData.type)
                if (data == null) {
                    module.close()
                    FoundYou.LOGGER.warn("Missing foundyou_map_data.json at {}, map skipped.", path)
                    continue
                }
                this.modules.put(data.id, module)?.close()
            } catch (e: Exception) {
                FoundYou.LOGGER.warn("Failed to load FoundYou map from {}: {}", path, e.message)
            }
        }
    }
}
