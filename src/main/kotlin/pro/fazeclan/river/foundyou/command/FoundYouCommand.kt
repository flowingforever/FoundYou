package pro.fazeclan.river.foundyou.command

import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.casual.arcade.commands.CommandTree
import net.minecraft.commands.CommandBuildContext
import net.minecraft.commands.CommandSourceStack

object FoundYouCommand : CommandTree<CommandSourceStack> {

    override fun create(buildContext: CommandBuildContext): LiteralArgumentBuilder<CommandSourceStack> {
        return CommandTree.buildLiteral("foundyou") {
            then(RoleCommand.command())
            then(ConfigCommand.command())
            then(PlayerCommand.command())
            then(AbilityCommand.command())
            then(MapCommand.command())
            then(RoomCommand.command())
        }
    }
}
