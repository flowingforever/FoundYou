package pro.fazeclan.river.foundyou.game.decision.command

import com.mojang.brigadier.Command
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import net.casual.arcade.commands.CommandTree
import net.casual.arcade.commands.utils.fail
import net.minecraft.commands.CommandBuildContext
import net.minecraft.commands.CommandSourceStack
import pro.fazeclan.river.foundyou.game.decision.FoundYouDecisionMinigame
import pro.fazeclan.river.foundyou.game.decision.FoundYouDecisionPhase
import pro.fazeclan.river.foundyou.game.decision.menu.MapVoteMenu

class FoundYouDecisionVoteCommand(
    private val voting: FoundYouDecisionMinigame
) : CommandTree<CommandSourceStack> {

    override fun create(buildContext: CommandBuildContext): LiteralArgumentBuilder<CommandSourceStack> {
        return CommandTree.buildLiteral("vote") {
            executes(::vote)
        }
    }

    private fun vote(context: CommandContext<CommandSourceStack>): Int {
        if (this.voting.state.isAt(FoundYouDecisionPhase.Playing)) {
            return context.source.fail("A game is already in progress.")
        }
        val player = context.source.playerOrException
        if (!this.voting.players.isPlaying(player)) {
            return context.source.fail("You aren't in the map voting area.")
        }
        MapVoteMenu.open(this.voting, player)
        return Command.SINGLE_SUCCESS
    }
}
