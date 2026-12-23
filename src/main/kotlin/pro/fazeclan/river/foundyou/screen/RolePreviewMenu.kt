package pro.fazeclan.river.foundyou.screen

import it.unimi.dsi.fastutil.objects.ReferenceSortedSets
import net.casual.arcade.guis.core.container.ContainerGui
import net.casual.arcade.guis.utils.ContainerType
import net.minecraft.core.component.DataComponentType
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ItemStackTemplate
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.BundleContents
import net.minecraft.world.item.component.ItemLore
import net.minecraft.world.item.component.TooltipDisplay
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.role.Faction
import pro.fazeclan.river.foundyou.role.Role
import pro.fazeclan.river.foundyou.util.FormattingUtil
import pro.fazeclan.river.foundyou.util.InventoryNbtUtil
import java.util.concurrent.atomic.AtomicInteger

object RolePreviewMenu {

    fun createAndShowPreview(player: ServerPlayer, role: Role) {
        val parsed = InventoryNbtUtil.parseRoleInventory(role.items, player.registryAccess())

        val gui = ContainerGui(player, ContainerType.Generic9x6, overrideInventory = false)
        gui.setTitle(FormattingUtil.translateFor(player, "foundyou.screen.role_preview.title", FormattingUtil.unparsed("role", role.name)))

        // Equipment row
        setSlot(gui, 0, parsed.equipment[EquipmentSlot.HEAD])
        setSlot(gui, 1, parsed.equipment[EquipmentSlot.CHEST])
        setSlot(gui, 2, parsed.equipment[EquipmentSlot.LEGS])
        setSlot(gui, 3, parsed.equipment[EquipmentSlot.FEET])
        setSlot(gui, 4, parsed.equipment[EquipmentSlot.OFFHAND])

        // Ability cycling
        val manager = FoundYou.abilityManager
        val displayList = role.abilities
            .mapNotNull { manager.registry[it] }
            .map { ability ->
                val item = ability.display.copy()
                item.set(DataComponents.CUSTOM_NAME, ability.getName(player))
                item.set(DataComponents.LORE, ItemLore(ability.getDescription(player)))
                item
            }

        if (displayList.isNotEmpty()) {
            val index = AtomicInteger(0)
            setSlot(gui, 6, displayList[0])

            val selectorItem = ItemStack(Items.BUNDLE).apply {
                set(DataComponents.CUSTOM_NAME, FormattingUtil.translateFor(player, "foundyou.screen.role_preview.ability_selection"))
                set(DataComponents.BUNDLE_CONTENTS, BundleContents(displayList.map { ItemStackTemplate.fromNonEmptyStack(it.copy()) }))
                set(
                    DataComponents.LORE,
                    ItemLore(listOf(FormattingUtil.translateFor(player, "foundyou.screen.role_preview.ability_selection.lore")))
                )
            }
            gui.setSlot(7, selectorItem) {
                val next = index.updateAndGet { (it + 1) % displayList.size }
                setSlot(gui, 6, displayList[next])
            }
        }

        // Description showcase
        setSlot(gui, 8, getDescriptionItem(player, role))

        // Separator
        val separator = ItemStack(Items.STAINED_GLASS_PANE.black).apply {
            set(DataComponents.TOOLTIP_DISPLAY,
                TooltipDisplay(true, true, ReferenceSortedSets.emptySet())
            )
            set(DataComponents.CUSTOM_NAME, Component.empty())
        }
        for (i in 0 until 9) {
            setSlot(gui, 9 + i, separator)
        }

        // Inventory (36 slots)
        for (i in parsed.contents.indices) {
            setSlot(gui, 18 + i, parsed.contents[i])
        }

        gui.open()
    }

    private fun getDescriptionItem(player: ServerPlayer, role: Role): ItemStack {
        val description = ItemStack(Items.NAME_TAG)
        val title = if (role.faction == Faction.HUNTERS) {
            FormattingUtil.translateFor(player, "foundyou.screen.role_preview.faction.hunter")
        } else {
            FormattingUtil.translateFor(player, "foundyou.screen.role_preview.faction.runner")
        }
        description.set(DataComponents.ITEM_NAME, title)

        val lore = mutableListOf<Component>(
            Component.empty(),
            FormattingUtil.parse("<!i><white>${role.description}</white>"),
            Component.empty()
        )
        if (role.isLimited) {
            lore.add(FormattingUtil.translateFor(player, "foundyou.screen.role_preview.limited", FormattingUtil.unparsed("max", role.maxPlayers)))
        } else {
            lore.add(FormattingUtil.translateFor(player, "foundyou.screen.role_preview.unlimited"))
        }
        description.set(DataComponents.LORE, ItemLore(lore))
        return description
    }

    private fun setSlot(gui: ContainerGui, slot: Int, stack: ItemStack?) {
        gui.setSlot(slot, stack?.copy() ?: ItemStack.EMPTY) {}
    }
}
