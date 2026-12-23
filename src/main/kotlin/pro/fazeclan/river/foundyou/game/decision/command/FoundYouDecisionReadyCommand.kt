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

class FoundYouDecisionReadyCommand(
    private val voting: FoundYouDecisionMinigame
) : CommandTree<CommandSourceStack> {

    override fun create(buildContext: CommandBuildContext): LiteralArgumentBuilder<CommandSourceStack> {
        return CommandTree.buildLiteral("ready") {
            executes(::ready)
        }
    }

    private fun ready(context: CommandContext<CommandSourceStack>): Int {
        if (!this.voting.state.isAt(FoundYouDecisionPhase.STARTING)) {
            return context.source.fail("The game isn't planned on starting just yet.")
        }
        val player = context.source.playerOrException
        if (!this.voting.players.isPlaying(player)) {
            return context.source.fail("You aren't in the map voting area.")
        }
        this.voting.ready(player, !this.voting.ready(player))
        return Command.SINGLE_SUCCESS
    }
}
