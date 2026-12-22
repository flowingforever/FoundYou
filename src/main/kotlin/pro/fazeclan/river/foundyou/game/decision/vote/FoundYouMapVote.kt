package pro.fazeclan.river.foundyou.game.decision.vote

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.RandomSource
import java.util.UUID

class FoundYouMapVote {

    private val votes = Object2ObjectOpenHashMap<UUID, Identifier>()

    fun vote(player: ServerPlayer, option: Identifier) {
        this.votes[player.uuid] = option
    }

    fun voteOf(player: ServerPlayer): Identifier? = this.votes[player.uuid]

    fun rescind(player: ServerPlayer): Boolean {
        return this.votes.remove(player.uuid) != null
    }

    fun votes(): Map<Identifier, Int> {
        val counts = linkedMapOf<Identifier, Int>()
        for (vote in this.votes.values) {
            counts.merge(vote, 1, Int::plus)
        }
        return counts
    }

    fun clear() {
        this.votes.clear()
    }

    fun selected(random: RandomSource): Identifier? {
        val counts = this.votes()
        val highest = counts.values.maxOrNull() ?: 0
        if (highest == 0) return null
        val winners = counts.entries.filter { it.value == highest }
        return winners[random.nextInt(winners.size)].key
    }
}
