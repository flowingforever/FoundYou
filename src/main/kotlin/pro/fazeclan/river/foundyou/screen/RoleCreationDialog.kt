package pro.fazeclan.river.foundyou.screen

import net.casual.arcade.guis.utils.dialog.ConfirmationDialog
import net.casual.arcade.guis.utils.dialog.CustomAll
import net.casual.arcade.guis.utils.dialog.DialogWidth
import net.minecraft.core.Holder
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.server.dialog.DialogAction
import net.minecraft.server.level.ServerPlayer
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.role.Faction
import pro.fazeclan.river.foundyou.role.Role
import pro.fazeclan.river.foundyou.util.FormattingUtil
import pro.fazeclan.river.foundyou.util.InventoryNbtUtil
import pro.fazeclan.river.foundyou.util.TextUtil
import java.util.UUID

object RoleCreationDialog {

    fun dialog(player: ServerPlayer) {
        val actionId = FoundYou.id("role_create_${UUID.randomUUID()}")

        FoundYou.dialogActions.register(actionId) { clicker, tag ->
            if (clicker != player) return@register
            val compound = tag as? CompoundTag ?: return@register

            val name = compound.getStringOr("name", "")
            val id = compound.getStringOr("key", "")
            if (id.isBlank()) {
                player.sendSystemMessage(TextUtil.formatLangFor(player, "foundyou.screen.role_create.error.empty_id"))
                return@register
            }

            val factionStr = compound.getStringOr("faction", "runners")
            val faction = runCatching { Faction.valueOf(factionStr.uppercase()) }.getOrDefault(Faction.RUNNERS)
            val maxPlayers = compound.getFloatOr("max_players", -1f).toInt()
            val abilities = TextUtil.stringListToAbilityIds(compound.getStringOr("abilities", ""))
            val description = compound.getStringOr("description", "")

            val inventorySnbt = InventoryNbtUtil.capturePlayerInventorySnbt(player)
            val created = FoundYou.roleManager.createRole(
                Role(name, id, inventorySnbt, faction, maxPlayers, abilities, description)
            )
            if (created) {
                player.sendSystemMessage(
                    TextUtil.formatLangFor(
                        player,
                        "foundyou.screen.role_create.created",
                        FormattingUtil.unparsed("name", name),
                        FormattingUtil.unparsed("id", id)
                    )
                )
            } else {
                player.sendSystemMessage(
                    TextUtil.formatLangFor(
                        player,
                        "foundyou.screen.role_create.failed",
                        FormattingUtil.unparsed("id", id)
                    )
                )
            }
        }

        val dialog = ConfirmationDialog {
            title = TextUtil.formatLangFor(player, "foundyou.screen.role_create.title")
            afterAction = DialogAction.CLOSE
            pause = false

            addPlainMessageBody(
                FormattingUtil.translateFor(player, "foundyou.screen.role_create.body.cancel")
            )
            addPlainMessageBody(
                FormattingUtil.translateFor(player, "foundyou.screen.role_create.body.inventory")
            )

            addTextInput("name") {
                label = FormattingUtil.translateFor(player, "foundyou.screen.role_create.input.name")
                maxLength = 64
            }
            addTextInput("key") {
                label = FormattingUtil.translateFor(player, "foundyou.screen.role_create.input.key")
                maxLength = 64
            }
            addTextInput("description") {
                width = DialogWidth(200)
                label = FormattingUtil.translateFor(player, "foundyou.screen.role_create.input.description")
                initial = "hai :3"
                maxLength = 1024
            }
            addSingleOptionInput("faction") {
                label = FormattingUtil.translateFor(player, "foundyou.screen.role_create.input.faction")
                entry("runners", FormattingUtil.translateFor(player, "foundyou.screen.role_create.input.faction.runners"), initial = true)
                entry("hunters", FormattingUtil.translateFor(player, "foundyou.screen.role_create.input.faction.hunters"), initial = false)
            }
            addNumberRangeInput("max_players") {
                label = FormattingUtil.translateFor(player, "foundyou.screen.role_create.input.max_players")
                rangeInfo(start = -1f, end = 20f, initial = -1f, step = 1f)
            }
            addTextInput("abilities") {
                label = FormattingUtil.translateFor(player, "foundyou.screen.role_create.input.abilities")
                maxLength = 256
            }

            yesButton {
                label = FormattingUtil.translateFor(player, "foundyou.screen.role_create.confirm")
                width = DialogWidth(100)
                action = CustomAll {
                    id = actionId
                }
            }
            noButton {
                label = FormattingUtil.translateFor(player, "foundyou.screen.role_create.cancel")
                width = DialogWidth(100)
            }
        }

        player.openDialog(Holder.direct(dialog))
    }
}
