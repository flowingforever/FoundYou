package pro.fazeclan.river.foundyou.role

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.resources.Identifier
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.ability.AbilityManager
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ThreadLocalRandom
import kotlin.io.path.extension
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.nameWithoutExtension

class RoleManager {

    val registry: MutableMap<String, Role> = ConcurrentHashMap()

    private val rolesFolder: Path = FabricLoader.getInstance().configDir
        .resolve(FoundYou.MOD_ID)
        .resolve("roles")

    fun getRole(id: String): Role? = registry[id]

    fun getLimitedRoles(): List<Role> = registry.values.filter { it.isLimited }.sorted()

    fun getLimitedRoles(faction: Faction): List<Role> =
        registry.values.filter { it.isLimited && it.faction == faction }.sorted()

    fun getUnlimitedRoles(): List<Role> = registry.values.filter { !it.isLimited }.sorted()

    fun getUnlimitedRoles(faction: Faction): List<Role> =
        registry.values.filter { !it.isLimited && it.faction == faction }.sorted()

    fun getRandomUnlimitedRole(): Role? {
        val roles = getUnlimitedRoles()
        if (roles.isEmpty()) return null
        return roles[ThreadLocalRandom.current().nextInt(roles.size)]
    }

    fun getRandomUnlimitedRole(faction: Faction): Role? {
        val roles = getUnlimitedRoles(faction)
        if (roles.isEmpty()) return null
        return roles[ThreadLocalRandom.current().nextInt(roles.size)]
    }

    fun getRoles(): List<Role> = registry.values.sorted()

    fun getRoles(faction: Faction): List<Role> =
        registry.values.filter { it.faction == faction }.sorted()

    fun reloadRegistry() {
        registry.clear()

        if (!Files.isDirectory(rolesFolder)) {
            try {
                Files.createDirectories(rolesFolder)
            } catch (e: Exception) {
                FoundYou.LOGGER.warn("Could not create roles folder: {}", e.message)
            }
            return
        }

        val files = try {
            rolesFolder.listDirectoryEntries().filter { it.extension.equals("json", ignoreCase = true) }
        } catch (e: Exception) {
            FoundYou.LOGGER.warn("Failed to list roles folder: {}", e.message)
            return
        }

        for (file in files) {
            try {
                val obj = JsonParser.parseString(Files.readString(file)).asJsonObject
                val id = file.nameWithoutExtension
                val name = obj.get("name")?.asString ?: "broken"
                val items = obj.get("inventory")?.asString ?: ""
                val factionStr = obj.get("faction")?.asString ?: "runners"
                val faction = runCatching { Faction.valueOf(factionStr.uppercase()) }.getOrDefault(Faction.RUNNERS)
                val maxPlayers = obj.get("max-players")?.asInt ?: -1
                val abilities = linkedSetOf<Identifier>()
                obj.getAsJsonArray("abilities")?.forEach { el ->
                    if (el.isJsonPrimitive) {
                        AbilityManager.parseAbilityId(el.asString)?.let { abilities.add(it) }
                    }
                }
                val description = obj.get("description")?.asString ?: ""
                registry[id] = Role(name, id, items, faction, maxPlayers, abilities, description)
            } catch (e: Exception) {
                FoundYou.LOGGER.warn("Failed to load role from {}: {}", file.fileName, e.message)
            }
        }
    }

    fun createRole(role: Role): Boolean {
        try {
            Files.createDirectories(rolesFolder)
        } catch (e: Exception) {
            FoundYou.LOGGER.warn("Failed to create roles directory: {}", e.message)
            return false
        }

        val file = rolesFolder.resolve("${role.id}.json")
        if (Files.exists(file)) {
            FoundYou.LOGGER.warn("Role '{}' already exists; skipping role creation", role.id)
            return false
        }

        val obj = JsonObject().apply {
            addProperty("name", role.name)
            addProperty("inventory", role.items)
            addProperty("faction", role.faction.name.lowercase())
            addProperty("max-players", role.maxPlayers)
            val arr = JsonArray()
            for (ability in role.abilities) {
                arr.add(ability.toString())
            }
            add("abilities", arr)
            addProperty("description", role.description)
        }

        return try {
            Files.writeString(file, GSON.toJson(obj))
            registry[role.id] = role
            true
        } catch (e: Exception) {
            FoundYou.LOGGER.warn("Failed to save role '{}': {}", role.id, e.message)
            false
        }
    }

    fun removeRole(role: Role) = removeRole(role.id)

    fun removeRole(id: String) {
        registry.remove(id)
        val file = rolesFolder.resolve("$id.json")
        try {
            Files.deleteIfExists(file)
        } catch (_: Exception) {
        }
    }

    companion object {
        private val GSON = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()
    }
}
