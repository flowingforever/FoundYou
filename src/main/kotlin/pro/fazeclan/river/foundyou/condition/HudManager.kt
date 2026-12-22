package pro.fazeclan.river.foundyou.condition

import net.casual.arcade.utils.player.sendActionBarMessage
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import pro.fazeclan.river.foundyou.util.FormattingUtil
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class HudManager {

    private val worldConditions = linkedMapOf<String, HudCondition>()
    private val playerConditions = ConcurrentHashMap<UUID, LinkedHashMap<String, HudCondition>>()

    @Suppress("UNCHECKED_CAST")
    fun <T : HudCondition> getOrCreateWorld(id: String, factory: () -> T): T {
        return worldConditions.getOrPut(id, factory) as T
    }

    fun removeWorld(id: String) {
        worldConditions.remove(id)
    }

    @Suppress("UNCHECKED_CAST")
    fun <T : HudCondition> getOrCreatePlayer(uuid: UUID, id: String, factory: () -> T): T {
        val map = playerConditions.computeIfAbsent(uuid) { linkedMapOf() }
        return map.getOrPut(id, factory) as T
    }

    fun removePlayerCondition(uuid: UUID, id: String) {
        playerConditions[uuid]?.remove(id)
    }

    fun clearPlayer(uuid: UUID) {
        playerConditions.remove(uuid)
    }

    fun tickAndRender(players: Collection<ServerPlayer>) {
        for (condition in worldConditions.values) {
            condition.tick()
        }
        for (map in playerConditions.values) {
            for (condition in map.values) {
                condition.tick()
            }
        }

        for (player in players) {
            val active = mutableListOf<HudCondition>()
            for (condition in worldConditions.values) {
                if (condition.shouldShow(player)) {
                    active.add(condition)
                }
            }
            val pMap = playerConditions[player.uuid]
            if (pMap != null) {
                for (condition in pMap.values) {
                    if (condition.shouldShow(player)) {
                        active.add(condition)
                    }
                }
            }

            active.sortBy { it.priority }

            val parts = active.mapNotNull { cond ->
                val text = cond.getHud()
                text.ifEmpty { null }
            }

            if (parts.isNotEmpty()) {
                val combined = parts.joinToString(" <dark_gray>|</dark_gray> ")
                player.sendActionBarMessage(FormattingUtil.parse(combined))
            } else {
                player.sendActionBarMessage(Component.empty())
            }
        }
    }

    fun clear() {
        worldConditions.clear()
        playerConditions.clear()
    }
}
