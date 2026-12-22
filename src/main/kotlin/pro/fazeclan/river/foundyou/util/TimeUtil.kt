package pro.fazeclan.river.foundyou.util

object TimeUtil {

    fun ticksIntoReadableFormat(ticks: Int): String {
        val seconds = maxOf(0, ticks / 20)
        return String.format("%d:%02d", seconds / 60, seconds % 60)
    }

    fun ticksIntoReadableFormat(ticks: Long): String {
        val seconds = maxOf(0L, ticks / 20L)
        return String.format("%d:%02d", seconds / 60L, seconds % 60L)
    }
}
