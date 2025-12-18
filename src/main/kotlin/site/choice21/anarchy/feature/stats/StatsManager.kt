package site.choice21.anarchy.feature.stats

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDeathEvent
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.plugin.java.JavaPlugin
import site.choice21.anarchy.database.DatabaseManager
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.*
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap

/**
 * Manager for player statistics tracking
 */
class StatsManager(
    private val plugin: JavaPlugin,
    private val databaseManager: DatabaseManager
) : Listener {
    
    private val playerStats = ConcurrentHashMap<UUID, PlayerStats>()
    private val playtimeSessions = ConcurrentHashMap<UUID, Instant>()
    
    init {
        // Stats are now loaded on-demand to improve startup performance
        plugin.logger.info("StatsManager initialized - stats will be loaded on-demand")
    }
    
    /**
     * Handle player join - load stats and start playtime tracking
     */
    @EventHandler
    fun onPlayerJoin(event: PlayerJoinEvent) {
        val player = event.player
        val uuid = player.uniqueId
        
        // Start playtime tracking immediately to avoid race conditions
        playtimeSessions[uuid] = Instant.now()
        plugin.logger.info("Started playtime session for ${player.name} at ${Instant.now()}")
        
        // Load or create stats
        loadPlayerStats(uuid).thenAccept { stats ->
            if (stats != null) {
                // Create a new copy with updated values
                val updatedStats = stats.copy(
                    playerName = player.name,
                    lastSeen = Instant.now()
                )
                playerStats[uuid] = updatedStats
                savePlayerStats(updatedStats)
                plugin.logger.info("Loaded existing stats for ${player.name} - playtime: ${updatedStats.playtimeMinutes} minutes")
            } else {
                // Create new stats
                val newStats = PlayerStats(uuid, player.name)
                playerStats[uuid] = newStats
                savePlayerStats(newStats)
                plugin.logger.info("Created new stats for ${player.name}")
            }
        }
    }
    
    /**
     * Handle player quit - update playtime and save stats
     */
    @EventHandler
    fun onPlayerQuit(event: PlayerQuitEvent) {
        val player = event.player
        val uuid = player.uniqueId
        
        // Update playtime
        playtimeSessions[uuid]?.let { sessionStart ->
            val sessionDuration = ChronoUnit.MINUTES.between(sessionStart, Instant.now())
            plugin.logger.info("Updating playtime for ${player.name}: session duration = ${sessionDuration} minutes")
            
            playerStats[uuid]?.let { stats ->
                val oldPlaytime = stats.playtimeMinutes
                stats.playtimeMinutes += sessionDuration
                stats.lastSeen = Instant.now()
                plugin.logger.info("Playtime updated for ${player.name}: ${oldPlaytime}m -> ${stats.playtimeMinutes}m (+${sessionDuration}m)")
                savePlayerStats(stats)
            }
        }
        
        playtimeSessions.remove(uuid)
    }
    
    /**
     * Handle player death - update death stats
     */
    @EventHandler(priority = EventPriority.MONITOR)
    fun onPlayerDeath(event: PlayerDeathEvent) {
        val victim = event.entity
        val victimUuid = victim.uniqueId
        
        playerStats[victimUuid]?.let { stats ->
            stats.deaths++
            stats.currentKillstreak = 0
            stats.lastDeathTime = Instant.now()
            
            // Check if killed by another player
            victim.killer?.let { killer ->
                val killerUuid = killer.uniqueId
                val killerName = killer.name
                
                stats.lastKiller = killerName
                
                // Update killer stats
                playerStats[killerUuid]?.let { killerStats ->
                    killerStats.kills++
                    killerStats.currentKillstreak++
                    killerStats.lastVictim = victim.name
                    killerStats.lastKillTime = Instant.now()
                    
                    // Update highest killstreak
                    if (killerStats.currentKillstreak > killerStats.highestKillstreak) {
                        killerStats.highestKillstreak = killerStats.currentKillstreak
                    }
                    
                    savePlayerStats(killerStats)
                }
            }
            
            savePlayerStats(stats)
        }
    }
    
    /**
     * Load player stats from database
     */
    private fun loadPlayerStats(uuid: UUID): CompletableFuture<PlayerStats?> {
        return databaseManager.executeQuerySingle(
            "SELECT * FROM player_stats WHERE player_uuid = ?",
            arrayOf(uuid.toString())
        ) { rs ->
            PlayerStats(
                playerUuid = UUID.fromString(rs.getString("player_uuid")),
                playerName = rs.getString("player_name"),
                kills = rs.getInt("kills"),
                deaths = rs.getInt("deaths"),
                currentKillstreak = rs.getInt("current_killstreak"),
                highestKillstreak = rs.getInt("highest_killstreak"),
                lastVictim = rs.getString("last_victim"),
                lastKiller = rs.getString("last_killer"),
                lastKillTime = rs.getString("last_kill_time")?.let { Instant.parse(it) },
                lastDeathTime = rs.getString("last_death_time")?.let { Instant.parse(it) },
                playtimeMinutes = rs.getLong("playtime_minutes"),
                lastSeen = Instant.parse(rs.getString("last_seen"))
            )
        }
    }
    
    /**
     * Save player stats to database
     */
    private fun savePlayerStats(stats: PlayerStats) {
        databaseManager.executeUpdate(
            """
            INSERT OR REPLACE INTO player_stats 
            (player_uuid, player_name, kills, deaths, current_killstreak, highest_killstreak, 
             last_victim, last_killer, last_kill_time, last_death_time, playtime_minutes, last_seen)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            stats.playerUuid.toString(),
            stats.playerName,
            stats.kills,
            stats.deaths,
            stats.currentKillstreak,
            stats.highestKillstreak,
            stats.lastVictim ?: "",
            stats.lastKiller ?: "",
            stats.lastKillTime?.toString() ?: "",
            stats.lastDeathTime?.toString() ?: "",
            stats.playtimeMinutes,
            stats.lastSeen.toString()
        ).thenAccept {
            plugin.logger.fine("Saved stats for ${stats.playerName}")
        }
    }
    
    /**
     * Get player stats
     */
    fun getPlayerStats(uuid: UUID): PlayerStats? {
        return playerStats[uuid]
    }
    
    /**
     * Get KDR ratio
     */
    fun getKDR(uuid: UUID): Double {
        val stats = playerStats[uuid] ?: return 0.0
        return if (stats.deaths == 0) stats.kills.toDouble() else stats.kills.toDouble() / stats.deaths.toDouble()
    }
    
    /**
     * Get formatted playtime
     */
    fun getFormattedPlaytime(uuid: UUID): String {
        val stats = playerStats[uuid] ?: return "0m"
        var minutes = stats.playtimeMinutes
        
        // Add current session playtime if player is online
        playtimeSessions[uuid]?.let { sessionStart ->
            val currentSessionMinutes = ChronoUnit.MINUTES.between(sessionStart, Instant.now())
            minutes += currentSessionMinutes
        }
        
        return when {
            minutes < 60 -> "${minutes}m"
            minutes < 1440 -> "${minutes / 60}h ${minutes % 60}m"
            else -> "${minutes / 1440}d ${(minutes % 1440) / 60}h"
        }
    }
    
    /**
     * Get top players by stat
     */
    fun getTopPlayersByKills(limit: Int = 10): List<PlayerStats> {
        return playerStats.values.sortedByDescending { it.kills }.take(limit.coerceAtMost(100))
    }
    
    fun getTopPlayersByKDR(limit: Int = 10): List<PlayerStats> {
        return playerStats.values.sortedByDescending { getKDR(it.playerUuid) }.take(limit.coerceAtMost(100))
    }
    
    fun getTopPlayersByKillstreak(limit: Int = 10): List<PlayerStats> {
        return playerStats.values.sortedByDescending { it.highestKillstreak }.take(limit.coerceAtMost(100))
    }
    
    fun getTopPlayersByPlaytime(limit: Int = 10): List<PlayerStats> {
        return playerStats.values.sortedByDescending { it.playtimeMinutes }.take(limit.coerceAtMost(100))
    }
}
