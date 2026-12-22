package pro.fazeclan.river.foundyou.game

import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.casual.arcade.minigame.Minigame
import net.casual.arcade.minigame.serialization.MinigameCreationContext
import net.casual.arcade.minigame.serialization.MinigameFactory
import net.casual.arcade.utils.serialization.codec.CodecProvider
import net.minecraft.resources.Identifier
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.module.FoundYouModules

class FoundYouMinigameFactory(
    private val map: Identifier
) : MinigameFactory {

    override fun create(context: MinigameCreationContext): Minigame {
        val addon = FoundYouModules.get(this.map)
            ?: FoundYouModules.ids().firstOrNull()?.let { FoundYouModules.get(it) }
            ?: error("No FoundYou map found for id '${this.map}' (place map archives in config/foundyou/maps)")
        return FoundYouGame(context.server, context.uuid, addon)
    }

    override fun codec(): MapCodec<out MinigameFactory> = codec

    companion object : CodecProvider<FoundYouMinigameFactory> {
        val DEFAULT_MAP: Identifier = FoundYou.id("default")

        override val id: Identifier = FoundYouGame.ID

        override val codec: MapCodec<out FoundYouMinigameFactory> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                Identifier.CODEC.optionalFieldOf("map", DEFAULT_MAP).forGetter(FoundYouMinigameFactory::map)
            ).apply(instance, ::FoundYouMinigameFactory)
        }
    }
}
