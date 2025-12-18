package site.choice21.anarchy.feature.bloodstains

import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import java.time.Instant
import java.util.*

/**
 * Data class representing a bloodstain
 * 
 * @property id The database ID
 * @property victimUuid The UUID of the victim
 * @property victimName The name of the victim
 * @property killerUuid The UUID of the killer (can be null)
 * @property killerName The name of the killer (can be null)
 * @property location The location where the death occurred
 * @property material The material used for the bloodstain
 * @property inventory Serialized inventory data
 * @property deathTime The time of death
 * @property cleaned Whether the bloodstain has been cleaned
 */
data class Bloodstain(
    val id: Int? = null,
    val victimUuid: UUID,
    val victimName: String,
    val killerUuid: UUID?,
    val killerName: String?,
    val location: Location,
    val material: Material,
    val inventory: String,
    val deathTime: Instant = Instant.now(),
    val cleaned: Boolean = false
)
