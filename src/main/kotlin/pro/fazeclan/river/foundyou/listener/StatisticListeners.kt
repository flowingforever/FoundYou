package pro.fazeclan.river.foundyou.listener

import pro.fazeclan.river.foundyou.event.GamePlayerDeathEvent
import pro.fazeclan.river.foundyou.event.GamePlayerEliminationEvent
import pro.fazeclan.river.foundyou.event.GamePlayerWinEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.game.FoundYouStats
import pro.fazeclan.river.foundyou.role.Faction

object StatisticListeners {

    fun register(game: FoundYouGame) {
        game.events.register<GamePlayerDeathEvent> { event ->
            if (event.game != game) return@register
            val stat = if (event.role.faction == Faction.HUNTERS) {
                FoundYouStats.DEATHS_AS_HUNTER
            } else {
                FoundYouStats.DEATHS_AS_RUNNER
            }
            game.stats.getOrCreateStat(event.player, stat).modify { it + 1 }
        }

        game.events.register<GamePlayerEliminationEvent> { event ->
            if (event.game != game) return@register
            val stat = if (event.eliminatorRole.faction == Faction.HUNTERS) {
                FoundYouStats.KILLS_AS_HUNTER
            } else {
                FoundYouStats.KILLS_AS_RUNNER
            }
            game.stats.getOrCreateStat(event.eliminator, stat).modify { it + 1 }
        }

        game.events.register<GamePlayerWinEvent> { event ->
            if (event.game != game) return@register
            val stat = if (event.faction == Faction.HUNTERS) {
                FoundYouStats.WINS_AS_HUNTER
            } else {
                FoundYouStats.WINS_AS_RUNNER
            }
            game.stats.getOrCreateStat(event.player, stat).modify { it + 1 }
        }
    }
}
