package site.choice21.anarchy.feature.stats

import java.time.Instant
import java.util.*

/**
 * Data class for player statistics
 */
data class PlayerStats(
    val playerUuid: UUID,
    val playerName: String,
    var kills: Int = 0,
    var deaths: Int = 0,
    var currentKillstreak: Int = 0,
    var highestKillstreak: Int = 0,
    var lastVictim: String? = null,
    var lastKiller: String? = null,
    var lastKillTime: Instant? = null,
    var lastDeathTime: Instant? = null,
    var playtimeMinutes: Long = 0,
    var lastSeen: Instant = Instant.now()
)

/**
 * Data class for kill events
 */
data class KillEvent(
    val killerUuid: UUID,
    val killerName: String,
    val victimUuid: UUID,
    val victimName: String,
    val timestamp: Instant,
    val weapon: String?
)
