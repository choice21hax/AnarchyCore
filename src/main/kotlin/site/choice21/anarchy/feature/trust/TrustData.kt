package site.choice21.anarchy.feature.trust

import java.time.Instant
import java.util.*

/**
 * Data class representing a player's trust information
 * 
 * @property id The database ID
 * @property playerUuid The UUID of the player
 * @property playerName The name of the player
 * @property trustScore The current trust score
 * @property createdAt When this trust record was created
 * @property updatedAt When this trust record was last updated
 */
data class TrustRecord(
    val id: Int? = null,
    val playerUuid: UUID,
    val playerName: String,
    val trustScore: Int,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now()
)

/**
 * Data class representing a trust history entry
 * 
 * @property id The database ID
 * @property targetUuid The UUID of the player whose trust was changed
 * @property targetName The name of the target player
 * @property changerUuid The UUID of the player who made the change
 * @property changerName The name of the changer
 * @property oldScore The previous trust score
 * @property newScore The new trust score
 * @property reason The reason for the change
 * @property changeTime When the change was made
 */
data class TrustHistory(
    val id: Int? = null,
    val targetUuid: UUID,
    val targetName: String,
    val changerUuid: UUID,
    val changerName: String,
    val oldScore: Int,
    val newScore: Int,
    val reason: String?,
    val changeTime: Instant = Instant.now()
)
