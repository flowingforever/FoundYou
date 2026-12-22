package pro.fazeclan.river.foundyou.role

import net.minecraft.resources.Identifier

class Role(
    val name: String,
    val id: String,
    val items: String,
    val faction: Faction,
    val maxPlayers: Int = -1,
    val abilities: MutableSet<Identifier> = linkedSetOf(),
    val description: String = ""
) : Comparable<Role> {

    val isLimited: Boolean
        get() = maxPlayers > -1

    override fun compareTo(other: Role): Int {
        return other.maxPlayers.compareTo(this.maxPlayers)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Role) return false
        return id == other.id
    }

    override fun hashCode(): Int = id.hashCode()
}
