package pro.fazeclan.river.foundyou.game.decision

import com.mojang.serialization.MapCodec
import net.casual.arcade.minigame.Minigame
import net.casual.arcade.minigame.serialization.MinigameCreationContext
import net.casual.arcade.minigame.serialization.MinigameFactory
import net.casual.arcade.utils.serialization.codec.CodecProvider
import net.minecraft.resources.Identifier

object FoundYouDecisionMinigameFactory : MinigameFactory, CodecProvider<FoundYouDecisionMinigameFactory> {

    override val id: Identifier = FoundYouDecisionMinigame.ID
    override val codec: MapCodec<out FoundYouDecisionMinigameFactory> = MapCodec.unit(this)

    override fun create(context: MinigameCreationContext): Minigame =
        FoundYouDecisionMinigame(context.server, context.uuid)

    override fun codec(): MapCodec<out MinigameFactory> = this.codec
}
