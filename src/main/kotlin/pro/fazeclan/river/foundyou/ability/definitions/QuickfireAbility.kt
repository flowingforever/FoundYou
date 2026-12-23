package pro.fazeclan.river.foundyou.ability.definitions

import net.casual.arcade.events.server.player.PlayerClientSwingHandEvent
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.projectile.arrow.AbstractArrow
import net.minecraft.world.entity.projectile.arrow.Arrow
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.ability.Ability
import pro.fazeclan.river.foundyou.game.FoundYouGame

class QuickfireAbility : Ability(FoundYou.id("quickfire"), ItemStack(Items.ARROW)) {

    override fun registerEvents(game: FoundYouGame) {
        game.events.register<PlayerClientSwingHandEvent> { event ->
            if (event.hand != InteractionHand.MAIN_HAND) return@register
            val player = event.player
            if (!hasAbility(player, game)) return@register

            val mainHand = player.mainHandItem
            if (!mainHand.`is`(Items.CROSSBOW)) return@register
            if (player.cooldowns.isOnCooldown(mainHand)) return@register
            if (!consumeArrow(player)) return@register

            shootArrow(game, player)
            player.cooldowns.addCooldown(mainHand, getDefaultInt(game, "cooldown_ticks", 30))
        }
    }

    private fun consumeArrow(player: ServerPlayer): Boolean {
        val inv = player.inventory
        for (i in 0 until inv.containerSize) {
            val stack = inv.getItem(i)
            if (stack.`is`(Items.ARROW) && stack.count > 0) {
                stack.shrink(1)
                return true
            }
        }
        return false
    }

    private fun shootArrow(game: FoundYouGame, player: ServerPlayer) {
        val level = game.level
        val speed = getDefaultDouble(game, "arrow_speed", 3.0)
        val arrow = Arrow(level, player, ItemStack(Items.ARROW), null)
        val velocity = player.lookAngle.normalize().scale(speed)
        arrow.deltaMovement = velocity
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED // TODO: Remove line if this becomes annoying
        level.addFreshEntity(arrow)
    }
}
