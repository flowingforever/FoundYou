package pro.fazeclan.river.foundyou.command

import com.mojang.brigadier.Command
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.casual.arcade.commands.CommandTree
import net.casual.arcade.commands.utils.argument
import net.casual.arcade.commands.utils.literal
import net.casual.arcade.commands.utils.requiresPermission
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.arguments.StringArgument
import net.minecraft.server.permissions.Permission
import net.minecraft.server.permissions.PermissionLevel
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.command.arguments.RoleArgument
import pro.fazeclan.river.foundyou.screen.RoleCreationDialog
import pro.fazeclan.river.foundyou.screen.RolePreviewMenu
import pro.fazeclan.river.foundyou.util.FormattingUtil
import pro.fazeclan.river.foundyou.util.InventoryNbtUtil
import pro.fazeclan.river.foundyou.util.TextUtil

object RoleCommand {

    fun command(): LiteralArgumentBuilder<CommandSourceStack> {
        return CommandTree.buildLiteral("role") {
            literal("create") {
                requiresPermission(PermissionLevel.GAMEMASTERS)
                executes { ctx ->
                    val player = ctx.source.player ?: return@executes Command.SINGLE_SUCCESS
                    RoleCreationDialog.dialog(player)
                    Command.SINGLE_SUCCESS
                }
            }

            literal("reload") {
                requiresPermission(PermissionLevel.GAMEMASTERS)
                executes { ctx ->
                    FoundYou.roleManager.reloadRegistry()
                    ctx.source.sendSystemMessage(
                        TextUtil.formatLangFor(ctx.source.player, "foundyou.command.role.reloaded")
                    )
                    Command.SINGLE_SUCCESS
                }
            }

            literal("getitems") {
                requiresPermission(FoundYou.id("role_get_items"), false)
                argument("role", StringArgument.word()) {
                    suggests(RoleArgument.SUGGESTIONS)
                    executes { ctx ->
                        val player = ctx.source.player ?: return@executes Command.SINGLE_SUCCESS
                        val role = RoleArgument.resolve(ctx, "role")
                        InventoryNbtUtil.applyInventorySnbt(player, role.items)
                        ctx.source.sendSystemMessage(
                            TextUtil.formatLangFor(ctx.source.player, "foundyou.command.role.given_items", FormattingUtil.unparsed("role", role.name))
                        )
                        Command.SINGLE_SUCCESS
                    }
                }
            }

            literal("preview") {
                argument("role", StringArgument.word()) {
                    suggests(RoleArgument.SUGGESTIONS)
                    executes { ctx ->
                        val player = ctx.source.player ?: return@executes Command.SINGLE_SUCCESS
                        val role = RoleArgument.resolve(ctx, "role")
                        RolePreviewMenu.createAndShowPreview(player, role)
                        Command.SINGLE_SUCCESS
                    }
                }
            }
        }
    }
}
