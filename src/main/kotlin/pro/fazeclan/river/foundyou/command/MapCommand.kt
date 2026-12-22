package pro.fazeclan.river.foundyou.command

import com.mojang.brigadier.Command
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.casual.arcade.commands.CommandTree
import net.casual.arcade.commands.utils.literal
import net.casual.arcade.commands.utils.requiresPermission
import net.minecraft.commands.CommandSourceStack
import net.minecraft.server.permissions.PermissionLevel
import pro.fazeclan.river.foundyou.module.FoundYouModules
import pro.fazeclan.river.foundyou.util.TextUtil

object MapCommand {

    fun command(): LiteralArgumentBuilder<CommandSourceStack> {
        return CommandTree.buildLiteral("map") {
            requiresPermission(PermissionLevel.GAMEMASTERS)

            literal("reload") {
                executes { ctx ->
                    FoundYouModules.reload(ctx.source.server)
                    ctx.source.sendSystemMessage(
                        TextUtil.formatLangFor(ctx.source.player, "foundyou.command.map.reloaded")
                    )
                    Command.SINGLE_SUCCESS
                }
            }
        }
    }
}
