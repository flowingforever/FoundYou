package pro.fazeclan.river.foundyou.command

import com.mojang.brigadier.Command
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.casual.arcade.commands.CommandTree
import net.casual.arcade.commands.utils.literal
import net.casual.arcade.commands.utils.requiresPermission
import net.minecraft.commands.CommandSourceStack
import net.minecraft.server.permissions.Permission
import net.minecraft.server.permissions.PermissionLevel
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.util.TextUtil

object ConfigCommand {

    fun command(): LiteralArgumentBuilder<CommandSourceStack> {
        return CommandTree.buildLiteral("config") {
            requiresPermission(PermissionLevel.GAMEMASTERS)

            literal("reload") {
                executes { ctx ->
                    FoundYou.config.reload()
                    ctx.source.sendSystemMessage(
                        TextUtil.formatLangFor(ctx.source.player, "foundyou.command.config.reloaded")
                    )
                    Command.SINGLE_SUCCESS
                }
            }
        }
    }
}
