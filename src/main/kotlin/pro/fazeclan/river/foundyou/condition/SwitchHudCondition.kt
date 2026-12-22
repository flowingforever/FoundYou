package pro.fazeclan.river.foundyou.condition

import net.minecraft.server.level.ServerPlayer

class SwitchHudCondition(
    private val initialAvailable: Boolean = true,
    var hudProvider: (SwitchHudCondition) -> String,
    var visibilityPredicate: (SwitchHudCondition, ServerPlayer) -> Boolean = { _, _ -> true },
    override val priority: Int = 200
) : HudCondition {

    override var isAvailable: Boolean = initialAvailable

    override fun getHud(): String = hudProvider(this)

    override fun shouldShow(viewer: ServerPlayer): Boolean = visibilityPredicate(this, viewer)

    override fun reset() {
        isAvailable = initialAvailable
    }
}
