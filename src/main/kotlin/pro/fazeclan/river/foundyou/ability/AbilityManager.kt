package pro.fazeclan.river.foundyou.ability

import net.minecraft.resources.Identifier
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.ability.definitions.*
import pro.fazeclan.river.foundyou.game.FoundYouGame

class AbilityManager {

    val registry: MutableMap<Identifier, Ability> = linkedMapOf()

    fun registerAbilities() {
        register(AdrenalineAbility())
        register(AmbushAbility())
        register(BrewerAbility())
        register(ConcealAbility())
        register(DashAbility())
        register(DisplacementAbility())
        register(EcholocateAbility())
        register(EnragedShriekAbility())
        register(LaserbeamAbility())
        register(NoisemakerAbility())
        register(ParryAbility())
        register(QuickfireAbility())
        register(QuiverAbility())
        register(RewindAbility())
        register(RollAbility())
        register(ScrapshotAbility())
        register(ExplodeAbility())
        register(ShrinkAbility())
        register(StalkAbility())
        register(TerrifyAbility())
        register(TrapAbility())
        register(MuzzleAbility())
    }

    fun getAbility(id: Identifier): Ability? = registry[id]

    fun getAbility(rawId: String): Ability? = parseAbilityId(rawId)?.let { registry[it] }

    fun reloadRegistry() {
        for (ability in registry.values) {
            ability.reload()
        }
    }

    fun registerEvents(game: FoundYouGame) {
        for (ability in registry.values) {
            ability.registerEvents(game)
        }
    }

    fun <T : Ability> register(ability: T): T {
        registry[ability.id] = ability
        return ability
    }

    fun unregister(ability: Ability) {
        registry.remove(ability.id)
    }

    companion object {
        fun parseAbilityId(raw: String): Identifier? {
            val trimmed = raw.trim().lowercase()
            if (trimmed.isEmpty()) return null
            return if (trimmed.contains(':')) {
                Identifier.tryParse(trimmed)
            } else {
                Identifier.tryBuild(FoundYou.MOD_ID, trimmed)
            }
        }
    }
}
