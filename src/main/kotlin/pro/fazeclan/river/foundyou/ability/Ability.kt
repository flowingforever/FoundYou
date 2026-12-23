package pro.fazeclan.river.foundyou.ability

import com.google.gson.JsonPrimitive
import com.mojang.datafixers.util.Pair
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.item.ItemStack
import pro.fazeclan.river.foundyou.condition.SwitchHudCondition
import pro.fazeclan.river.foundyou.condition.TimedHudCondition
import pro.fazeclan.river.foundyou.condition.TimedUseHudCondition
import pro.fazeclan.river.foundyou.config.FoundYouConfig
import pro.fazeclan.river.foundyou.event.GameAddPlayerEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.role.Faction
import pro.fazeclan.river.foundyou.util.FormattingUtil
import pro.fazeclan.river.foundyou.util.RoleUtil

abstract class Ability(
    val id: Identifier,
    val display: ItemStack
) {

    protected val config: FoundYouConfig = FoundYouConfig("abilities/${id.path}.json")

    val nameKey: String
        get() = "ability.${id.namespace}.${id.path}.name"

    val descriptionKey: String
        get() = "ability.${id.namespace}.${id.path}.description"

    open fun registerEvents(game: FoundYouGame) {}

    fun reload() {
        config.reload()
    }

    fun getName(player: ServerPlayer? = null): MutableComponent {
        val raw = FormattingUtil.rawLang(nameKey, player)
        return FormattingUtil.parse("<!i>$raw")
    }

    fun getDescription(player: ServerPlayer? = null): List<Component> {
        val raw = FormattingUtil.rawLang(descriptionKey, player)
        return raw.split("<newline>").map { line ->
            FormattingUtil.parse("<!i><white>$line</white>")
        }
    }

    fun listConfigPrimitives(): Map<String, JsonPrimitive> = config.listLeafPrimitives()

    fun getConfigPrimitive(key: String): JsonPrimitive? = config.getPrimitive(key)

    fun getDefaultString(key: String, def: String): String = config.getString(key, def)

    fun getDefaultInt(key: String, def: Int): Int = config.getInt(key, def)

    fun getDefaultLong(key: String, def: Long): Long = config.getLong(key, def)

    fun getDefaultDouble(key: String, def: Double): Double = config.getDouble(key, def)

    fun getDefaultBoolean(key: String, def: Boolean): Boolean = config.getBoolean(key, def)

    fun getDefaultString(game: FoundYouGame, key: String, def: String): String {
        val override = game.roomSettings.getAbilityValue(id, key) ?: return getDefaultString(key, def)
        return override.toString()
    }

    fun getDefaultInt(game: FoundYouGame, key: String, def: Int): Int {
        val override = game.roomSettings.getAbilityValue(id, key) ?: return getDefaultInt(key, def)
        return (override as? Number)?.toInt() ?: getDefaultInt(key, def)
    }

    fun getDefaultLong(game: FoundYouGame, key: String, def: Long): Long {
        val override = game.roomSettings.getAbilityValue(id, key) ?: return getDefaultLong(key, def)
        return (override as? Number)?.toLong() ?: getDefaultLong(key, def)
    }

    fun getDefaultDouble(game: FoundYouGame, key: String, def: Double): Double {
        val override = game.roomSettings.getAbilityValue(id, key) ?: return getDefaultDouble(key, def)
        return (override as? Number)?.toDouble() ?: getDefaultDouble(key, def)
    }

    fun getDefaultBoolean(game: FoundYouGame, key: String, def: Boolean): Boolean {
        val override = game.roomSettings.getAbilityValue(id, key) ?: return getDefaultBoolean(key, def)
        return (override as? Boolean) ?: getDefaultBoolean(key, def)
    }

    fun hasAbility(player: ServerPlayer, game: FoundYouGame): Boolean {
        val role = RoleUtil.getRole(player, game.values) ?: return false
        return role.abilities.contains(id)
    }

    fun buildUses(max: Int, used: Int): String {
        val sb = StringBuilder()
        for (i in 0 until max) {
            if (i < max - used) {
                sb.append("<green>■</green> ")
            } else {
                sb.append("<red>■</red> ")
            }
        }
        return sb.toString().trim()
    }

    fun initializeAbilityCondition(
        event: GameAddPlayerEvent,
        hud: (TimedHudCondition) -> String
    ): TimedHudCondition {
        val condition = event.game.hud.getOrCreatePlayer(event.player.uuid, "${id}_ability") {
            TimedHudCondition(hudProvider = hud, priority = 200)
        }
        condition.reset()
        condition.hudProvider = hud
        return condition
    }

    fun initializeAbilitySwitchCondition(
        event: GameAddPlayerEvent,
        hud: (SwitchHudCondition) -> String
    ): SwitchHudCondition {
        val condition = event.game.hud.getOrCreatePlayer(event.player.uuid, "${id}_ability") {
            SwitchHudCondition(initialAvailable = true, hudProvider = hud, priority = 200)
        }
        condition.reset()
        condition.hudProvider = hud
        return condition
    }

    fun initializeAbilityUsesCondition(
        event: GameAddPlayerEvent,
        maxUses: Int,
        hud: (TimedUseHudCondition) -> String
    ): TimedUseHudCondition {
        val condition = event.game.hud.getOrCreatePlayer(event.player.uuid, "${id}_ability") {
            TimedUseHudCondition(maxUses = maxUses, useHudProvider = hud, priority = 200)
        }
        condition.reset()
        condition.useHudProvider = hud
        return condition
    }

    fun isRunner(player: ServerPlayer, game: FoundYouGame): Boolean {
        val role = RoleUtil.getRole(player, game.values) ?: return false
        return role.faction == Faction.RUNNERS
    }

    fun isHunter(player: ServerPlayer, game: FoundYouGame): Boolean {
        val role = RoleUtil.getRole(player, game.values) ?: return false
        return role.faction == Faction.HUNTERS
    }

    protected fun hideArmor(game: FoundYouGame, target: ServerPlayer) {
        val packet = ClientboundSetEquipmentPacket(
            target.id,
            listOf(
                Pair.of(EquipmentSlot.HEAD, ItemStack.EMPTY),
                Pair.of(EquipmentSlot.CHEST, ItemStack.EMPTY),
                Pair.of(EquipmentSlot.LEGS, ItemStack.EMPTY),
                Pair.of(EquipmentSlot.FEET, ItemStack.EMPTY)
            )
        )
        for (viewer in game.level.players()) {
            if (viewer == target) continue
            viewer.connection.send(packet)
        }
    }

    protected fun showArmor(game: FoundYouGame, target: ServerPlayer) {
        val packet = ClientboundSetEquipmentPacket(
            target.id,
            listOf(
                Pair.of(EquipmentSlot.HEAD, target.getItemBySlot(EquipmentSlot.HEAD).copy()),
                Pair.of(EquipmentSlot.CHEST, target.getItemBySlot(EquipmentSlot.CHEST).copy()),
                Pair.of(EquipmentSlot.LEGS, target.getItemBySlot(EquipmentSlot.LEGS).copy()),
                Pair.of(EquipmentSlot.FEET, target.getItemBySlot(EquipmentSlot.FEET).copy())
            )
        )
        for (viewer in game.level.players()) {
            if (viewer == target) continue
            viewer.connection.send(packet)
        }
    }
}
