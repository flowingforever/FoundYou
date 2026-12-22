package pro.fazeclan.river.foundyou.condition

import net.minecraft.server.level.ServerPlayer

open class TimedHudCondition(
    var hudProvider: (TimedHudCondition) -> String,
    var visibilityPredicate: (TimedHudCondition, ServerPlayer) -> Boolean = { _, _ -> true },
    override val priority: Int = 200
) : HudCondition {

    var duration: Long = 0L

    override val isAvailable: Boolean
        get() = duration <= 0L

    override fun getHud(): String = hudProvider(this)

    override fun shouldShow(viewer: ServerPlayer): Boolean = visibilityPredicate(this, viewer)

    override fun tick() {
        if (duration > 0L) {
            duration--
        }
    }

    override fun reset() {
        duration = 0L
    }
}
