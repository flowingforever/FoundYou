package pro.fazeclan.river.foundyou.game

import net.casual.arcade.minigame.stats.StatType
import net.casual.arcade.minigame.utils.MinigameRegistries
import net.minecraft.core.Holder
import net.minecraft.core.Registry
import pro.fazeclan.river.foundyou.FoundYou

object FoundYouStats {

    val KILLS_AS_HUNTER: Holder.Reference<StatType<Int>> = register("kills_as_hunter")
    val DEATHS_AS_HUNTER: Holder.Reference<StatType<Int>> = register("deaths_as_hunter")
    val WINS_AS_HUNTER: Holder.Reference<StatType<Int>> = register("wins_as_hunter")
    val GAMES_PLAYED_AS_HUNTER: Holder.Reference<StatType<Int>> = register("games_played_as_hunter")

    val KILLS_AS_RUNNER: Holder.Reference<StatType<Int>> = register("kills_as_runner")
    val DEATHS_AS_RUNNER: Holder.Reference<StatType<Int>> = register("deaths_as_runner")
    val WINS_AS_RUNNER: Holder.Reference<StatType<Int>> = register("wins_as_runner")
    val GAMES_PLAYED_AS_RUNNER: Holder.Reference<StatType<Int>> = register("games_played_as_runner")

    val EXPERIENCE: Holder.Reference<StatType<Int>> = register("experience")
    val GAMES_PLAYED: Holder.Reference<StatType<Int>> = register("games_played")

    // Achievement-like counters (replaces Jarona AchievementManager)
    val ACHIEVEMENT_HUNTER_WIN: Holder.Reference<StatType<Int>> = register("hunter_win")
    val ACHIEVEMENT_RUNNER_WIN: Holder.Reference<StatType<Int>> = register("runner_win")

    fun register() {
        // Triggers static initialization of all stat types
    }

    private fun register(path: String): Holder.Reference<StatType<Int>> {
        return Registry.registerForHolder(MinigameRegistries.STAT_TYPES, FoundYou.id(path), StatType.int32())
    }
}
