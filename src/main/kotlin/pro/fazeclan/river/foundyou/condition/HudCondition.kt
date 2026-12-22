package pro.fazeclan.river.foundyou.condition

import net.minecraft.server.level.ServerPlayer

interface HudCondition {
    val isAvailable: Boolean
    val priority: Int get() = 100
    fun getHud(): String
    fun shouldShow(viewer: ServerPlayer): Boolean = true
    fun tick() {}
    fun reset() {}
}
