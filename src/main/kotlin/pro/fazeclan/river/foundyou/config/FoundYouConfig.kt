package pro.fazeclan.river.foundyou.config

import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import net.fabricmc.loader.api.FabricLoader
import pro.fazeclan.river.foundyou.FoundYou
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

class FoundYouConfig(private val relativePath: String) {

    private val file: Path = FabricLoader.getInstance().configDir
        .resolve(FoundYou.MOD_ID)
        .resolve(relativePath)

    private var root: JsonObject = JsonObject()

    init {
        ensureExists(overwrite = false)
        reload()
    }

    private fun ensureExists(overwrite: Boolean) {
        if (!overwrite && Files.exists(file)) return
        Files.createDirectories(file.parent)
        val resourcePath = "data/${FoundYou.MOD_ID}/config/$relativePath"
        val bundled = FoundYou.container.findPath(resourcePath).orElse(null)
        if (bundled != null && Files.exists(bundled)) {
            Files.copy(bundled, file, StandardCopyOption.REPLACE_EXISTING)
        } else if (!Files.exists(file)) {
            Files.writeString(file, "{}")
        }
    }

    fun reload() {
        try {
            if (!Files.exists(file)) {
                ensureExists(overwrite = false)
            }
            val text = Files.readString(file)
            val parsed = JsonParser.parseString(text)
            root = if (parsed.isJsonObject) parsed.asJsonObject else JsonObject()
        } catch (e: Exception) {
            FoundYou.LOGGER.warn("Failed to reload config {}: {}", relativePath, e.message)
            root = JsonObject()
        }
    }

    fun save() {
        try {
            Files.createDirectories(file.parent)
            Files.writeString(file, GSON.toJson(root))
        } catch (e: Exception) {
            FoundYou.LOGGER.warn("Failed to save config {}: {}", relativePath, e.message)
        }
    }

    fun reset() {
        ensureExists(overwrite = true)
        reload()
    }

    private fun findElement(path: String): JsonElement? {
        val parts = path.split('.')
        var current: JsonElement = root
        for (part in parts) {
            if (current !is JsonObject) return null
            current = current.get(part)
                ?: current.get(part.replace('-', '_'))
                ?: current.get(part.replace('_', '-'))
                ?: return null
        }
        return current
    }

    fun getPrimitive(path: String): JsonPrimitive? {
        val el = findElement(path) ?: return null
        return if (el.isJsonPrimitive) el.asJsonPrimitive else null
    }

    fun listLeafPrimitives(): Map<String, JsonPrimitive> {
        val result = linkedMapOf<String, JsonPrimitive>()
        fun walk(prefix: String, obj: JsonObject) {
            for ((rawKey, value) in obj.entrySet()) {
                val key = normalizeKey(rawKey)
                val fullPath = if (prefix.isEmpty()) key else "$prefix.$key"
                when {
                    value.isJsonObject -> walk(fullPath, value.asJsonObject)
                    value.isJsonPrimitive -> result[fullPath] = value.asJsonPrimitive
                }
            }
        }
        walk("", root)
        return result
    }

    fun getRaw(path: String): Any? {
        val el = findElement(path) ?: return null
        return elementToAny(el)
    }

    fun getString(path: String, default: String): String {
        val el = findElement(path) ?: return default
        return if (el.isJsonPrimitive) el.asString else default
    }

    fun getBoolean(path: String, default: Boolean): Boolean {
        val el = findElement(path) ?: return default
        return if (el.isJsonPrimitive && el.asJsonPrimitive.isBoolean) el.asBoolean else default
    }

    fun getInt(path: String, default: Int): Int {
        val el = findElement(path) ?: return default
        return if (el.isJsonPrimitive && el.asJsonPrimitive.isNumber) el.asInt else default
    }

    fun getLong(path: String, default: Long): Long {
        val el = findElement(path) ?: return default
        return if (el.isJsonPrimitive && el.asJsonPrimitive.isNumber) el.asLong else default
    }

    fun getDouble(path: String, default: Double): Double {
        val el = findElement(path) ?: return default
        return if (el.isJsonPrimitive && el.asJsonPrimitive.isNumber) el.asDouble else default
    }

    fun getStringList(path: String, default: List<String> = emptyList()): List<String> {
        val el = findElement(path) ?: return default
        if (!el.isJsonArray) return default
        return el.asJsonArray.mapNotNull { if (it.isJsonPrimitive) it.asString else null }
    }

    private fun elementToAny(el: JsonElement): Any? {
        return when {
            el.isJsonPrimitive -> {
                val p: JsonPrimitive = el.asJsonPrimitive
                when {
                    p.isBoolean -> p.asBoolean
                    p.isNumber -> {
                        val d = p.asDouble
                        if (d == d.toLong().toDouble() && !p.asString.contains('.')) p.asInt else d
                    }
                    else -> p.asString
                }
            }
            el.isJsonArray -> el.asJsonArray.mapNotNull { elementToAny(it) }
            else -> null
        }
    }

    companion object {
        private val GSON = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()

        fun normalizeKey(path: String): String = path.replace('-', '_')
    }
}
