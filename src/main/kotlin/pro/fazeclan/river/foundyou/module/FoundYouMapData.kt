package pro.fazeclan.river.foundyou.module

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.casual.arcade.minigame.data.MinigameData
import net.casual.arcade.minigame.data.MinigameDataProvider
import net.casual.arcade.minigame.data.MinigameDataType
import net.casual.arcade.utils.file.ReadableArchive
import net.casual.arcade.utils.file.ReadableArchive.Companion.parseJson
import net.casual.arcade.utils.math.location.Location
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import pro.fazeclan.river.foundyou.FoundYou

class FoundYouMapData(
    val name: String = "...?",
    val id: Identifier = FoundYou.id("unknown"),
    val credits: String = "Made by ???",
    val spawn: Location = Location.DEFAULT,
    val hunterSpawn: Location = Location.DEFAULT,
    val initialTime: Long = 3600L,
    val graceLength: Long = 400L,
    val maxGameLength: Long = -1L,
    val additionalTime: Int = 900
) : MinigameData {

    override fun type(): MinigameDataType<*> = type

    companion object : MinigameDataProvider<FoundYouMapData> {
        private const val DATA_FILE = "foundyou_map_data.json"

        val DEFAULT = FoundYouMapData()

        override val type: MinigameDataType<FoundYouMapData> = MinigameDataType(FoundYou.id("map_data"))

        val codec: Codec<FoundYouMapData> = RecordCodecBuilder.create { instance ->
            instance.group(
                Codec.STRING.optionalFieldOf("name", "...?").forGetter(FoundYouMapData::name),
                Identifier.CODEC.optionalFieldOf("id", FoundYou.id("unknown")).forGetter(FoundYouMapData::id),
                Codec.STRING.optionalFieldOf("credits", "Made by ???").forGetter(FoundYouMapData::credits),
                Location.CODEC.optionalFieldOf("spawn", Location.DEFAULT).forGetter(FoundYouMapData::spawn),
                Location.CODEC.optionalFieldOf("hunter_spawn", Location.DEFAULT).forGetter(FoundYouMapData::hunterSpawn),
                Codec.LONG.optionalFieldOf("initial_time", 3600L).forGetter(FoundYouMapData::initialTime),
                Codec.LONG.optionalFieldOf("grace_length", 400L).forGetter(FoundYouMapData::graceLength),
                Codec.LONG.optionalFieldOf("max_game_length", -1L).forGetter(FoundYouMapData::maxGameLength),
                Codec.INT.optionalFieldOf("additional_time", 900).forGetter(FoundYouMapData::additionalTime)
            ).apply(instance, ::FoundYouMapData)
        }

        override fun get(archive: ReadableArchive, server: MinecraftServer): FoundYouMapData {
            return archive.parseJson(DATA_FILE, this.codec, server).getOrThrow()
        }
    }
}
