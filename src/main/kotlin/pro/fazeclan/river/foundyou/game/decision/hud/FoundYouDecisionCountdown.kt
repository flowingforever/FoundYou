package pro.fazeclan.river.foundyou.game.decision.hud

import net.casual.arcade.utils.time.MinecraftTimeDuration
import net.casual.arcade.virtual.visuals.bossbar.VirtualBossbar
import net.casual.arcade.virtual.visuals.transition.Transition
import net.minecraft.server.level.ServerPlayer
import pro.fazeclan.river.foundyou.game.decision.FoundYouDecisionMinigame
import pro.fazeclan.river.foundyou.util.FormattingUtil

class FoundYouDecisionCountdown(private val voting: FoundYouDecisionMinigame) : Transition {

    private val bossbar = VirtualBossbar()

    override fun beforeTransition(players: Collection<ServerPlayer>, interval: MinecraftTimeDuration, updates: Int) {
        this.voting.visuals.addBossbar(this.bossbar)
    }

    override fun updateTransition(
        players: Collection<ServerPlayer>,
        current: Int,
        total: Int,
        remaining: MinecraftTimeDuration
    ) {
        this.bossbar.title.set(
            FormattingUtil.translate("foundyou.voting.starting", FormattingUtil.unparsed("seconds", total - current))
        )
    }

    override fun afterTransition(players: Collection<ServerPlayer>) {
        this.voting.visuals.removeBossbar(this.bossbar)
    }
}
