package site.choice21.anarchy.feature.spawnprot

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.EntityTargetEvent
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.scheduler.BukkitTask
import io.papermc.paper.threadedregions.scheduler.ScheduledTask
import site.choice21.anarchy.config.SpawnProtectionConfig
import site.choice21.anarchy.database.DatabaseManager
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.*
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

/**
 * Manager for spawn protection feature
 * 
 * @property plugin The plugin instance
 * @property databaseManager The database manager
 * @property config The spawn protection configuration
 */
class SpawnProtectionManager(
    private val plugin: JavaPlugin,
    private val databaseManager: DatabaseManager,
    private val config: SpawnProtectionConfig
) : Listener {
    
    private val protectedPlayers = mutableMapOf<UUID, Instant>()
    private val protectionTasks = mutableMapOf<UUID, ScheduledTask>()
    
    init {
        // Load existing protection records
        loadProtectionRecords()
    }
    
    /**
     * Load existing protection records from database
     */
    private fun loadProtectionRecords() {
        databaseManager.executeQuery(
            "SELECT * FROM spawn_protection WHERE is_active = TRUE",
            emptyArray()
        ) { rs ->
            val playerUuid = UUID.fromString(rs.getString("player_uuid"))
            val endTime = Instant.parse(rs.getString("protection_end_time"))
            
            // Check if protection is still valid
            if (endTime.isAfter(Instant.now())) {
                protectedPlayers[playerUuid] = endTime
                
                // Schedule removal
                scheduleProtectionRemoval(playerUuid, endTime)
            } else {
                // Mark as inactive in database
                markProtectionInactive(playerUuid)
            }
        }.thenAccept { records ->
            plugin.logger.info("Loaded ${records.size} active spawn protections from database")
        }
    }
    
    /**
     * Handle player join event - grant spawn protection
     */
    @EventHandler
    fun onPlayerJoin(event: PlayerJoinEvent) {
        if (!config.enabled) return
        
        val player = event.player
        grantSpawnProtection(player)
    }
    
    /**
     * Handle player quit event - cancel protection task
     */
    @EventHandler
    fun onPlayerQuit(event: PlayerQuitEvent) {
        val player = event.player
        
        // Cancel any pending removal task
        protectionTasks[player.uniqueId]?.cancel()
        protectionTasks.remove(player.uniqueId)
    }
    
    /**
     * Handle entity damage event - prevent damage to protected players
     */
    @EventHandler(priority = EventPriority.HIGH)
    fun onEntityDamage(event: EntityDamageEvent) {
        if (!config.enabled) return
        
        val entity = event.entity
        if (entity !is Player) return
        
        if (isPlayerProtected(entity.uniqueId)) {
            event.isCancelled = true
            
            // Show protection message to player
            entity.sendMessage(
                Component.text("You are protected by spawn protection!")
                    .color(NamedTextColor.AQUA)
            )
        }
    }
    
    /**
     * Handle entity target event - prevent mobs from targeting protected players
     */
    @EventHandler(priority = EventPriority.HIGH)
    fun onEntityTarget(event: EntityTargetEvent) {
        if (!config.enabled) return
        
        val target = event.target
        if (target !is Player) return
        
        if (isPlayerProtected(target.uniqueId)) {
            event.isCancelled = true
        }
    }
    
    /**
     * Grant spawn protection to a player
     */
    private fun grantSpawnProtection(player: Player) {
        val endTime = Instant.now().plus(config.protectionTime)
        
        // Update local cache
        protectedPlayers[player.uniqueId] = endTime
        
        // Update database
        saveProtectionRecord(player.uniqueId, player.name, endTime, true)
        
        // Schedule removal
        scheduleProtectionRemoval(player.uniqueId, endTime)
        
        // Notify player
        player.sendMessage(
            Component.text("You have been granted spawn protection for ${formatDuration(config.protectionTime)}!")
                .color(NamedTextColor.GREEN)
        )
        
        player.sendMessage(
            Component.text("You cannot take damage during this time.")
                .color(NamedTextColor.YELLOW)
        )
    }
    
    /**
     * Save a protection record to the database
     */
    private fun saveProtectionRecord(playerUuid: UUID, playerName: String, endTime: Instant, isActive: Boolean) {
        databaseManager.executeUpdate(
            """
            INSERT OR REPLACE INTO spawn_protection 
            (player_uuid, player_name, protection_end_time, is_active)
            VALUES (?, ?, ?, ?)
            """.trimIndent(),
            playerUuid.toString(),
            playerName,
            endTime.toString(),
            isActive
        ).thenAccept {
            plugin.logger.fine("Saved protection record for $playerName")
        }
    }
    
    /**
     * Mark protection as inactive in database
     */
    private fun markProtectionInactive(playerUuid: UUID) {
        databaseManager.executeUpdate(
            "UPDATE spawn_protection SET is_active = FALSE WHERE player_uuid = ?",
            playerUuid.toString()
        ).thenAccept {
            plugin.logger.fine("Marked protection as inactive for $playerUuid")
        }
    }
    
    /**
     * Schedule removal of spawn protection
     */
    private fun scheduleProtectionRemoval(playerUuid: UUID, endTime: Instant) {
        val delay = Instant.now().until(endTime, ChronoUnit.MILLIS)
        
        // Use Folia's global region scheduler for delayed tasks
        val task = plugin.server.globalRegionScheduler.runDelayed(plugin, { 
            removeSpawnProtection(playerUuid, "expired")
        }, delay / 50) // Convert milliseconds to ticks
        
        protectionTasks[playerUuid] = task
    }
    
    /**
     * Remove spawn protection from a player
     */
    private fun removeSpawnProtection(playerUuid: UUID, reason: String) {
        protectedPlayers.remove(playerUuid)
        protectionTasks.remove(playerUuid)
        
        // Update database
        markProtectionInactive(playerUuid)
        
        // Notify player if they're online
        val player = Bukkit.getPlayer(playerUuid)
        if (player != null && player.isOnline) {
            when (reason) {
                "expired" -> {
                    player.sendMessage(
                        Component.text("Your spawn protection has expired!")
                            .color(NamedTextColor.RED)
                    )
                    player.sendMessage(
                        Component.text("You can now take damage.")
                            .color(NamedTextColor.YELLOW)
                    )
                }
                else -> {
                    player.sendMessage(
                        Component.text("Your spawn protection has been removed.")
                            .color(NamedTextColor.RED)
                    )
                }
            }
        }
    }
    
    /**
     * Check if a player is currently protected
     */
    fun isPlayerProtected(playerUuid: UUID): Boolean {
        val endTime = protectedPlayers[playerUuid]
        return endTime != null && endTime.isAfter(Instant.now())
    }
    
    /**
     * Get remaining protection time for a player
     */
    fun getRemainingProtectionTime(playerUuid: UUID): Duration? {
        val endTime = protectedPlayers[playerUuid]
        return if (endTime != null && endTime.isAfter(Instant.now())) {
            Duration.between(Instant.now(), endTime)
        } else {
            null
        }
    }
    
    /**
     * Manually remove protection from a player
     */
    fun removeProtection(playerUuid: UUID): CompletableFuture<Boolean> {
        return CompletableFuture.supplyAsync {
            if (isPlayerProtected(playerUuid)) {
                // Cancel any pending task
                protectionTasks[playerUuid]?.cancel()
                protectionTasks.remove(playerUuid)
                
                // Remove protection
                removeSpawnProtection(playerUuid, "manual")
                true
            } else {
                false
            }
        }
    }
    
    /**
     * Format duration for display
     */
    private fun formatDuration(duration: java.time.Duration): String {
        val seconds = duration.seconds
        return when {
            seconds < 60 -> "${seconds}s"
            seconds < 3600 -> "${seconds / 60}m ${seconds % 60}s"
            seconds < 86400 -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
            else -> "${seconds / 86400}d ${(seconds % 86400) / 3600}h"
        }
    }
}
