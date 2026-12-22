package pro.fazeclan.river.foundyou.condition

import net.minecraft.server.level.ServerPlayer

class TimedUseHudCondition(
    val maxUses: Int,
    var useHudProvider: (TimedUseHudCondition) -> String,
    var useVisibilityPredicate: (TimedUseHudCondition, ServerPlayer) -> Boolean = { _, _ -> true },
    override val priority: Int = 200
) : HudCondition {

    var duration: Long = 0L
    var uses: Int = 0

    override val isAvailable: Boolean
        get() = duration <= 0L && uses < maxUses

    fun increaseUses() {
        uses++
    }

    override fun getHud(): String = useHudProvider(this)

    override fun shouldShow(viewer: ServerPlayer): Boolean = useVisibilityPredicate(this, viewer)

    override fun tick() {
        if (duration > 0L) {
            duration--
        }
    }

    override fun reset() {
        duration = 0L
        uses = 0
    }
}
