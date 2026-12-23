package pro.fazeclan.river.foundyou.ability.definitions

import net.casual.arcade.utils.TimeUtils.Ticks
import net.minecraft.core.component.DataComponents
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.alchemy.PotionContents
import net.minecraft.world.item.component.Consumable
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.ability.Ability
import pro.fazeclan.river.foundyou.event.GameAddPlayerEvent
import pro.fazeclan.river.foundyou.event.GameRemovePlayerEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.util.FormattingUtil
import java.util.Optional
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ThreadLocalRandom

class BrewerAbility : Ability(FoundYou.id("brewer"),
    ItemStack(Items.POTION).apply {
        set(DataComponents.POTION_CONTENTS, PotionContents(Optional.empty(), Optional.of(0x8BAFE0), emptyList(), Optional.empty()))
    }
) {

    override fun registerEvents(game: FoundYouGame) {
        val activeBrewers = ConcurrentHashMap.newKeySet<UUID>()

        fun scheduleNext(player: ServerPlayer, delayTicks: Int, intervalTicks: Int) {
            game.scheduler.schedule(delayTicks.Ticks) {
                if (game.closed || !activeBrewers.contains(player.uuid)) return@schedule
                brewFor(game, player)
                scheduleNext(player, intervalTicks, intervalTicks)
            }
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            val player = event.player
            val interval = getDefaultInt(game, "interval", 45) * 20
            activeBrewers.add(player.uuid)
            scheduleNext(player, 20, interval)
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            activeBrewers.remove(event.player.uuid)
        }
    }

    private fun brewFor(game: FoundYouGame, player: ServerPlayer) {
        val potion = randomPotion(game, player)
        player.inventory.add(potion)
        player.sendSystemMessage(FormattingUtil.translateFor(player, "ability.foundyou.brewer.conjured"))
    }

    private fun randomPotion(game: FoundYouGame, player: ServerPlayer): ItemStack {
        return when (ThreadLocalRandom.current().nextInt(5)) {
            0 -> potionOfRevitalization(player)
            1 -> vileConcoction(player)
            2 -> oneWingedAngel(game, player)
            3 -> deathsDance(game, player)
            else -> nearPerfectedAmbrosia(game, player)
        }
    }

    private fun potionOfRevitalization(player: ServerPlayer): ItemStack {
        return ItemStack(Items.SPLASH_POTION).apply {
            set(DataComponents.CUSTOM_NAME, FormattingUtil.translateFor(player, "ability.foundyou.brewer.potion.revitalization"))
            set(
                DataComponents.POTION_CONTENTS,
                PotionContents(
                    Optional.empty(),
                    Optional.of(0xFF00FF),
                    listOf(
                        MobEffectInstance(MobEffects.INSTANT_HEALTH, 1, 0, false, false, true),
                        MobEffectInstance(MobEffects.REGENERATION, 5 * 20, 1, false, false, true)
                    ),
                    Optional.empty()
                )
            )
        }
    }

    private fun vileConcoction(player: ServerPlayer): ItemStack {
        return ItemStack(Items.LINGERING_POTION).apply {
            set(DataComponents.CUSTOM_NAME, FormattingUtil.translateFor(player, "ability.foundyou.brewer.potion.vile_concoction"))
            set(
                DataComponents.POTION_CONTENTS,
                PotionContents(
                    Optional.empty(),
                    Optional.of(0x808000),
                    listOf(
                        MobEffectInstance(MobEffects.WEAKNESS, 3 * 20, 2, false, false, true),
                        MobEffectInstance(MobEffects.NAUSEA, 3 * 20, 0, false, false, true),
                        MobEffectInstance(MobEffects.MINING_FATIGUE, 3 * 20, 2, false, false, true)
                    ),
                    Optional.empty()
                )
            )
        }
    }

    private fun oneWingedAngel(game: FoundYouGame, player: ServerPlayer): ItemStack {
        val drinkSeconds = getDefaultDouble(game, "drink_duration.one_winged_angel", 0.8).toFloat()
        return ItemStack(Items.POTION).apply {
            set(DataComponents.CUSTOM_NAME, FormattingUtil.translateFor(player, "ability.foundyou.brewer.potion.one_winged_angel"))
            set(
                DataComponents.CONSUMABLE,
                Consumable.builder()
                    .consumeSeconds(drinkSeconds)
                    .sound(SoundEvents.GENERIC_DRINK)
                    .build()
            )
            set(
                DataComponents.POTION_CONTENTS,
                PotionContents(
                    Optional.empty(),
                    Optional.of(0x008080),
                    listOf(
                        MobEffectInstance(MobEffects.SLOW_FALLING, 4 * 20, 1, false, false, true),
                        MobEffectInstance(MobEffects.SPEED, 6 * 20, 1, false, false, true)
                    ),
                    Optional.empty()
                )
            )
        }
    }

    private fun deathsDance(game: FoundYouGame, player: ServerPlayer): ItemStack {
        val drinkSeconds = getDefaultDouble(game, "drink_duration.deaths_dance", 0.8).toFloat()
        return ItemStack(Items.POTION).apply {
            set(DataComponents.CUSTOM_NAME, FormattingUtil.translateFor(player, "ability.foundyou.brewer.potion.deaths_dance"))
            set(
                DataComponents.CONSUMABLE,
                Consumable.builder()
                    .consumeSeconds(drinkSeconds)
                    .sound(SoundEvents.GENERIC_DRINK)
                    .build()
            )
            set(
                DataComponents.POTION_CONTENTS,
                PotionContents(
                    Optional.empty(),
                    Optional.of(0x800080),
                    listOf(
                        MobEffectInstance(MobEffects.WITHER, 7 * 20, 1, false, false, true),
                        MobEffectInstance(MobEffects.SPEED, 10 * 20, 2, false, false, true)
                    ),
                    Optional.empty()
                )
            )
        }
    }

    private fun nearPerfectedAmbrosia(game: FoundYouGame, player: ServerPlayer): ItemStack {
        val drinkSeconds = getDefaultDouble(game, "drink_duration.near_perfected_ambrosia", 0.8).toFloat()
        return ItemStack(Items.POTION).apply {
            set(DataComponents.CUSTOM_NAME, FormattingUtil.translateFor(player, "ability.foundyou.brewer.potion.ambrosia"))
            set(
                DataComponents.CONSUMABLE,
                Consumable.builder()
                    .consumeSeconds(drinkSeconds)
                    .sound(SoundEvents.GENERIC_DRINK)
                    .build()
            )
            set(
                DataComponents.POTION_CONTENTS,
                PotionContents(
                    Optional.empty(),
                    Optional.of(0xFFA500),
                    listOf(
                        MobEffectInstance(MobEffects.INSTANT_HEALTH, 1, 1, false, false, true),
                        MobEffectInstance(MobEffects.REGENERATION, 10 * 20, 1, false, false, true),
                        MobEffectInstance(MobEffects.NAUSEA, 10 * 20, 0, false, false, true)
                    ),
                    Optional.empty()
                )
            )
        }
    }
}
