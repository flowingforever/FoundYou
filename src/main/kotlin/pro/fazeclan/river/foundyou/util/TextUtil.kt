package pro.fazeclan.river.foundyou.util

import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
import net.minecraft.network.chat.MutableComponent
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import pro.fazeclan.river.foundyou.ability.AbilityManager

object TextUtil {

    fun formatComponent(message: String): MutableComponent {
        return FormattingUtil.parse(FormattingUtil.rawLang("foundyou.prefix") + message)
    }

    fun formatLang(key: String, vararg resolvers: TagResolver): MutableComponent {
        return FormattingUtil.parse(FormattingUtil.rawLang("foundyou.prefix") + FormattingUtil.rawLang(key), *resolvers)
    }

    fun formatLangFor(player: ServerPlayer?, key: String, vararg resolvers: TagResolver): MutableComponent {
        return FormattingUtil.parse(
            FormattingUtil.rawLang("foundyou.prefix", player) + FormattingUtil.rawLang(key, player),
            *resolvers
        )
    }

    fun stringListToSet(input: String): MutableSet<String> {
        if (input.isBlank()) return linkedSetOf()
        return input.replace(" ", "")
            .split(",")
            .filter { it.isNotEmpty() }
            .toMutableSet()
    }

    fun stringListToAbilityIds(input: String): MutableSet<Identifier> {
        if (input.isBlank()) return linkedSetOf()
        return input.replace(" ", "")
            .split(",")
            .mapNotNull { AbilityManager.parseAbilityId(it) }
            .toMutableSet()
    }
}
