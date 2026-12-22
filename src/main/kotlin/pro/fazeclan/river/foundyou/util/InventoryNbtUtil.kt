package pro.fazeclan.river.foundyou.util

import net.casual.arcade.utils.ArcadeUtils
import net.minecraft.core.RegistryAccess
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.nbt.TagParser
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.storage.TagValueInput
import net.minecraft.world.level.storage.TagValueOutput
import pro.fazeclan.river.foundyou.FoundYou

object InventoryNbtUtil {

    data class ParsedRoleInventory(
        val contents: Array<ItemStack>,
        val equipment: Map<EquipmentSlot, ItemStack>
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as ParsedRoleInventory

            if (!contents.contentEquals(other.contents)) return false
            if (equipment != other.equipment) return false

            return true
        }

        override fun hashCode(): Int {
            var result = contents.contentHashCode()
            result = 31 * result + equipment.hashCode()
            return result
        }
    }

    fun capturePlayerInventorySnbt(player: ServerPlayer): String {
        val fullTag = ArcadeUtils.scopedProblemReporter { reporter ->
            val output = TagValueOutput.createWithContext(reporter, player.registryAccess())
            player.saveWithoutId(output)
            output.buildResult()
        }
        val filtered = CompoundTag()
        fullTag.getList("Inventory").ifPresent { filtered.put("Inventory", it.copy()) }
        fullTag.getCompound("equipment").ifPresent { filtered.put("equipment", it.copy()) }
        return filtered.toString()
    }

    fun applyInventorySnbt(player: ServerPlayer, snbt: String) {
        if (snbt.isBlank()) return
        try {
            val parsed = TagParser.parseCompoundFully(snbt)
            val currentTag = ArcadeUtils.scopedProblemReporter { reporter ->
                val output = TagValueOutput.createWithContext(reporter, player.registryAccess())
                player.saveWithoutId(output)
                output.buildResult()
            }
            parsed.getList("Inventory").ifPresent { currentTag.put("Inventory", it.copy()) }
            parsed.getCompound("equipment").ifPresent { currentTag.put("equipment", it.copy()) }

            ArcadeUtils.scopedProblemReporter { reporter ->
                val input = TagValueInput.create(reporter, player.registryAccess(), currentTag)
                player.load(input)
            }
            player.inventoryMenu.broadcastChanges()
        } catch (e: Exception) {
            FoundYou.LOGGER.warn("Failed to apply role inventory SNBT: {}", e.message)
        }
    }

    fun parseRoleInventory(snbt: String, registryAccess: RegistryAccess): ParsedRoleInventory {
        val contents = Array(36) { ItemStack.EMPTY }
        val equipment = linkedMapOf<EquipmentSlot, ItemStack>()
        if (snbt.isBlank()) return ParsedRoleInventory(contents, equipment)

        try {
            val root = TagParser.parseCompoundFully(snbt)
            val ops = registryAccess.createSerializationContext(NbtOps.INSTANCE)

            root.getList("Inventory").ifPresent { invList ->
                for (i in 0 until invList.size) {
                    val itemTag = invList.getCompound(i).orElse(null) ?: continue
                    val slot = itemTag.getByteOr("Slot", -1).toInt() and 0xFF
                    if (slot < contents.size) {
                        ItemStack.CODEC.parse(ops, itemTag).result().ifPresent { stack ->
                            contents[slot] = stack
                        }
                    }
                }
            }

            root.getCompound("equipment").ifPresent { eqTag ->
                for (key in eqTag.keySet()) {
                    val itemTag = eqTag.getCompound(key).orElse(null) ?: continue
                    val slot = when (key.lowercase()) {
                        "head" -> EquipmentSlot.HEAD
                        "chest" -> EquipmentSlot.CHEST
                        "legs" -> EquipmentSlot.LEGS
                        "feet" -> EquipmentSlot.FEET
                        "offhand", "off_hand" -> EquipmentSlot.OFFHAND
                        "mainhand", "main_hand" -> EquipmentSlot.MAINHAND
                        else -> null
                    } ?: continue
                    ItemStack.CODEC.parse(ops, itemTag).result().ifPresent { stack ->
                        equipment[slot] = stack
                    }
                }
            }
        } catch (e: Exception) {
            FoundYou.LOGGER.warn("Failed to parse role inventory SNBT: {}", e.message)
        }

        return ParsedRoleInventory(contents, equipment)
    }
}
