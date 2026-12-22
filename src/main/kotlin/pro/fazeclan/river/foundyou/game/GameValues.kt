package pro.fazeclan.river.foundyou.game

import java.util.concurrent.ConcurrentHashMap

class GameValues {

    private val values = ConcurrentHashMap<String, Any>()

    fun <T : Any> setValue(key: String, value: T): T {
        values[key] = value
        return value
    }

    fun setNullable(key: String, value: Any?) {
        if (value == null) {
            values.remove(key)
        } else {
            values[key] = value
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> getValue(key: String): T? = values[key] as? T

    @Suppress("UNCHECKED_CAST")
    fun <T> getValue(key: String, default: T): T {
        val raw = values[key] ?: return default
        return when {
            default is Long && raw is Number -> raw.toLong() as T
            default is Int && raw is Number -> raw.toInt() as T
            default is Double && raw is Number -> raw.toDouble() as T
            else -> (raw as? T) ?: default
        }
    }

    fun has(key: String): Boolean = values.containsKey(key)

    fun remove(key: String) {
        values.remove(key)
    }

    fun clear() {
        values.clear()
    }
}
