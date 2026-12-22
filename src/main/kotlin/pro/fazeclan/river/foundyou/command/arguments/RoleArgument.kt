package pro.fazeclan.river.foundyou.command.arguments

import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.exceptions.CommandSyntaxException
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType
import com.mojang.brigadier.suggestion.SuggestionProvider
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.arguments.StringArgument
import net.minecraft.commands.suggestions.SuggestionProviders
import net.minecraft.network.chat.Component
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.role.Role

object RoleArgument {

    private val ERROR_REGISTRY_EMPTY = SimpleCommandExceptionType(
        Component.literal("The game role registry is empty!")
    )

    private val ERROR_REGISTRY_NO_KEY = SimpleCommandExceptionType(
        Component.literal("The game role registry does not have this role!")
    )

    val SUGGESTIONS: SuggestionProvider<CommandSourceStack> = SuggestionProviders.serverOnly { _, _, builder ->
        FoundYou.roleManager.registry.keys.forEach { builder.suggest(it) }
        builder.buildFuture()
    }

    @Throws(CommandSyntaxException::class)
    fun resolve(ctx: CommandContext<CommandSourceStack>, name: String): Role {
        val registry = FoundYou.roleManager.registry
        if (registry.isEmpty()) {
            throw ERROR_REGISTRY_EMPTY.create()
        }
        val key = StringArgument.getString(ctx, name)
        return registry[key] ?: throw ERROR_REGISTRY_NO_KEY.create()
    }
}
