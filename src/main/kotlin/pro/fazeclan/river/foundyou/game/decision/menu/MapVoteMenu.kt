package pro.fazeclan.river.foundyou.game.decision.menu

import net.casual.arcade.guis.core.container.ContainerGui
import net.casual.arcade.guis.utils.ContainerType
import net.casual.arcade.utils.player.sendSound
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.ItemLore
import pro.fazeclan.river.foundyou.game.decision.FoundYouDecisionMinigame
import pro.fazeclan.river.foundyou.module.FoundYouModules
import pro.fazeclan.river.foundyou.util.FormattingUtil

object MapVoteMenu {

    fun open(voting: FoundYouDecisionMinigame, player: ServerPlayer) {
        val maps = FoundYouModules.allData()
        val rows = (1 + ((maps.size - 1).coerceAtLeast(0) / 9)).coerceIn(1, 6)
        val containerType = when (rows) {
            1 -> ContainerType.Generic9x1
            2 -> ContainerType.Generic9x2
            3 -> ContainerType.Generic9x3
            4 -> ContainerType.Generic9x4
            5 -> ContainerType.Generic9x5
            else -> ContainerType.Generic9x6
        }

        val gui = ContainerGui(player, containerType, overrideInventory = false)
        gui.setTitle(FormattingUtil.translateFor(player, "foundyou.voting.title"))

        val voteCounts = voting.votes.votes()
        val currentVote = voting.votes.voteOf(player)

        maps.forEachIndexed { index, mapData ->
            if (index >= containerType.slots) return@forEachIndexed

            val count = voteCounts[mapData.id] ?: 0
            val isSelected = currentVote == mapData.id

            val displayItem = ItemStack(Items.PAPER)
            displayItem.set(DataComponents.ITEM_NAME, FormattingUtil.parse("<!i>${mapData.name}"))

            val lore = mutableListOf<Component>(
                FormattingUtil.parse("<!i>${mapData.credits}"),
                Component.empty(),
                FormattingUtil.translateFor(player, "foundyou.voting.votes", FormattingUtil.unparsed("count", count))
            )
            if (isSelected) {
                lore.add(FormattingUtil.translateFor(player, "foundyou.voting.selected"))
                displayItem.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)
            } else {
                lore.add(FormattingUtil.translateFor(player, "foundyou.voting.click_to_vote"))
            }
            displayItem.set(DataComponents.LORE, ItemLore(lore))

            gui.setSlot(index, displayItem) {
                if (isSelected) {
                    voting.votes.rescind(player)
                    player.sendSound(SoundEvents.NOTE_BLOCK_BIT.value(), source = SoundSource.PLAYERS, volume = 1.0f, pitch = 0.7f)
                } else {
                    voting.votes.vote(player, mapData.id)
                    player.sendSound(SoundEvents.NOTE_BLOCK_BIT.value(), source = SoundSource.PLAYERS, volume = 1.0f, pitch = 1.5f)
                }
                open(voting, player)
            }
        }

        gui.open()
    }
}
