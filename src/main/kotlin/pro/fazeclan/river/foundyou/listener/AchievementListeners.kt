package pro.fazeclan.river.foundyou.listener

import pro.fazeclan.river.foundyou.event.GamePlayerWinEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.game.FoundYouStats
import pro.fazeclan.river.foundyou.role.Faction

object AchievementListeners {

    fun register(game: FoundYouGame) {
        game.events.register<GamePlayerWinEvent> { event ->
            if (event.game != game) return@register
            val stat = if (event.faction == Faction.RUNNERS) {
                FoundYouStats.ACHIEVEMENT_RUNNER_WIN
            } else {
                FoundYouStats.ACHIEVEMENT_HUNTER_WIN
            }
            game.stats.getOrCreateStat(event.player, stat).modify { 1 }
        }
    }
}
