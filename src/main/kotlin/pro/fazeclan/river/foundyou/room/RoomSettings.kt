package pro.fazeclan.river.foundyou.room

import net.minecraft.resources.Identifier
import pro.fazeclan.river.foundyou.FoundYou
import pro.fazeclan.river.foundyou.config.FoundYouConfig
import pro.fazeclan.river.foundyou.role.Role
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.floor

class RoomSettings(
    var open: Boolean = false,
    var friendlyFire: Boolean? = null,
    var roleChanceDividend: Double? = null,
    var hunters: Int? = null,
    val abilityOverrides: MutableMap<Identifier, MutableMap<String, Any>> = ConcurrentHashMap(),
    val disabledRoles: MutableSet<String> = ConcurrentHashMap.newKeySet(),
    val roleMaxPlayersOverrides: MutableMap<String, Int> = ConcurrentHashMap()
) {
    fun effectiveFriendlyFire(): Boolean =
        friendlyFire ?: FoundYou.config.getBoolean("friendly_fire", true)

    fun effectiveRoleChanceDividend(): Double =
        roleChanceDividend ?: FoundYou.config.getDouble("role_chance_dividend", 2.0)

    fun resolveHunterCount(playerCount: Int): Int {
        if (playerCount <= 0) return 0
        val configured = hunters ?: return (1 + floor(playerCount / 7.5)).toInt().coerceAtMost(playerCount)
        val maxHunters = (playerCount - 1).coerceAtLeast(1)
        return configured.coerceIn(1, maxHunters)
    }

    fun setAbilityOverride(abilityId: Identifier, key: String, value: Any) {
        val normalized = FoundYouConfig.normalizeKey(key)
        abilityOverrides.computeIfAbsent(abilityId) { ConcurrentHashMap() }[normalized] = value
    }

    fun clearAbilityOverride(abilityId: Identifier, key: String): Boolean {
        val normalized = FoundYouConfig.normalizeKey(key)
        val map = abilityOverrides[abilityId] ?: return false
        val removed = map.remove(normalized) != null
        if (map.isEmpty()) {
            abilityOverrides.remove(abilityId)
        }
        return removed
    }

    fun clearAbilityOverrides(abilityId: Identifier): Boolean {
        return abilityOverrides.remove(abilityId) != null
    }

    fun getAbilityValue(abilityId: Identifier, key: String): Any? {
        val normalized = FoundYouConfig.normalizeKey(key)
        return abilityOverrides[abilityId]?.get(normalized)
    }

    fun isRoleEnabled(roleId: String): Boolean = !disabledRoles.contains(roleId)

    fun setRoleEnabled(roleId: String, enabled: Boolean) {
        if (enabled) {
            disabledRoles.remove(roleId)
        } else {
            disabledRoles.add(roleId)
        }
    }

    fun getEffectiveMaxPlayers(role: Role): Int = roleMaxPlayersOverrides[role.id] ?: role.maxPlayers

    fun setRoleMaxPlayers(roleId: String, maxPlayers: Int) {
        roleMaxPlayersOverrides[roleId] = maxPlayers
    }

    fun clearRoleMaxPlayers(roleId: String): Boolean = roleMaxPlayersOverrides.remove(roleId) != null

    fun resetRole(roleId: String) {
        disabledRoles.remove(roleId)
        roleMaxPlayersOverrides.remove(roleId)
    }

    fun copy(): RoomSettings {
        val copiedOverrides = ConcurrentHashMap<Identifier, MutableMap<String, Any>>()
        for ([abilityId, map] in abilityOverrides) {
            copiedOverrides[abilityId] = ConcurrentHashMap(map)
        }
        val copiedDisabled = ConcurrentHashMap.newKeySet<String>().apply { addAll(disabledRoles) }
        val copiedMaxPlayers = ConcurrentHashMap(roleMaxPlayersOverrides)
        return RoomSettings(
            open = open,
            friendlyFire = friendlyFire,
            roleChanceDividend = roleChanceDividend,
            hunters = hunters,
            abilityOverrides = copiedOverrides,
            disabledRoles = copiedDisabled,
            roleMaxPlayersOverrides = copiedMaxPlayers
        )
    }
}
