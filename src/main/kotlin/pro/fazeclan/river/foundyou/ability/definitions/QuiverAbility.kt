package pro.fazeclan.river.foundyou.ability.definitions

import net.casual.arcade.utils.TimeUtils.Ticks
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.ability.Ability
import pro.fazeclan.river.foundyou.event.GameAddPlayerEvent
import pro.fazeclan.river.foundyou.event.GameRemovePlayerEvent
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.util.FormattingUtil
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class QuiverAbility : Ability(FoundYou.id("quiver"), ItemStack(Items.SPECTRAL_ARROW)) {

    override fun registerEvents(game: FoundYouGame) {
        val activeQuivers = ConcurrentHashMap.newKeySet<UUID>()

        fun scheduleNext(player: ServerPlayer, delayTicks: Int, intervalTicks: Int) {
            game.scheduler.schedule(delayTicks.Ticks) {
                if (game.closed || !activeQuivers.contains(player.uuid)) return@schedule
                player.inventory.add(ItemStack(Items.ARROW))
                player.sendSystemMessage(FormattingUtil.translateFor(player, "ability.foundyou.quiver.gained"))
                scheduleNext(player, intervalTicks, intervalTicks)
            }
        }

        game.events.register<GameAddPlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            val interval = getDefaultInt(game, "interval", 30) * 20
            activeQuivers.add(event.player.uuid)
            scheduleNext(event.player, 20, interval)
        }

        game.events.register<GameRemovePlayerEvent> { event ->
            if (event.game != game || !event.role.abilities.contains(id)) return@register
            activeQuivers.remove(event.player.uuid)
        }
    }
}
