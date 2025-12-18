package site.choice21.anarchy.feature.trust

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.java.JavaPlugin
import site.choice21.anarchy.config.TrustConfig
import site.choice21.anarchy.database.DatabaseManager
import java.time.Instant
import java.util.*
import java.util.concurrent.CompletableFuture

/**
 * Manager for trust system
 * 
 * @property plugin The plugin instance
 * @property databaseManager The database manager
 * @property config The trust configuration
 */
class TrustManager(
    private val plugin: JavaPlugin,
    private val databaseManager: DatabaseManager,
    private val config: TrustConfig
) : Listener {
    
    private val trustRecords = mutableMapOf<UUID, TrustRecord>()
    private val miniMessage = MiniMessage.miniMessage()
    
    init {
        // Load existing trust records
        loadTrustRecords()
    }
    
    /**
     * Load all trust records from database
     */
    private fun loadTrustRecords() {
        databaseManager.executeQuery(
            "SELECT * FROM trust",
            emptyArray()
        ) { rs ->
            TrustRecord(
                id = rs.getInt("id"),
                playerUuid = UUID.fromString(rs.getString("player_uuid")),
                playerName = rs.getString("player_name"),
                trustScore = rs.getInt("trust_score"),
                createdAt = Instant.parse(rs.getString("created_at")),
                updatedAt = Instant.parse(rs.getString("updated_at"))
            )
        }.thenAccept { records ->
            records.forEach { record ->
                trustRecords[record.playerUuid] = record
            }
            plugin.logger.info("Loaded ${records.size} trust records from database")
        }
    }
    
    /**
     * Handle player join event - create trust record if it doesn't exist
     */
    @EventHandler
    fun onPlayerJoin(event: PlayerJoinEvent) {
        val player = event.player
        
        if (!trustRecords.containsKey(player.uniqueId)) {
            createTrustRecord(player.uniqueId, player.name, config.startingTrust)
        }
    }
    
    /**
     * Create a new trust record
     */
    private fun createTrustRecord(playerUuid: UUID, playerName: String, startingTrust: Int): CompletableFuture<TrustRecord> {
        return databaseManager.executeUpdate(
            "INSERT INTO trust (player_uuid, player_name, trust_score) VALUES (?, ?, ?)",
            playerUuid.toString(),
            playerName,
            startingTrust
        ).thenApply {
            val record = TrustRecord(
                playerUuid = playerUuid,
                playerName = playerName,
                trustScore = startingTrust
            )
            trustRecords[playerUuid] = record
            record
        }
    }
    
    /**
     * Get a player's trust record
     */
    fun getTrustRecord(playerUuid: UUID): TrustRecord? {
        return trustRecords[playerUuid]
    }
    
    /**
     * Get a player's trust score
     */
    fun getTrustScore(playerUuid: UUID): Int {
        return trustRecords[playerUuid]?.trustScore ?: config.startingTrust
    }
    
    /**
     * Update a player's trust score
     */
    fun updateTrustScore(
        targetUuid: UUID,
        targetName: String,
        changerUuid: UUID,
        changerName: String,
        newScore: Int,
        reason: String?
    ): CompletableFuture<Boolean> {
        val currentRecord = trustRecords[targetUuid]
        if (currentRecord == null) {
            return createTrustRecord(targetUuid, targetName, config.startingTrust).thenCompose { record ->
                updateTrustScore(targetUuid, targetName, changerUuid, changerName, newScore, reason)
            }
        }
        
        val oldScore = currentRecord.trustScore
        
        return databaseManager.executeUpdate(
            "UPDATE trust SET trust_score = ?, player_name = ?, updated_at = ? WHERE player_uuid = ?",
            newScore,
            targetName,
            Instant.now().toString(),
            targetUuid.toString()
        ).thenCompose {
            // Add to history
            databaseManager.executeUpdate(
                """
                INSERT INTO trust_history 
                (target_uuid, target_name, changer_uuid, changer_name, old_score, new_score, reason)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                targetUuid.toString(),
                targetName,
                changerUuid.toString(),
                changerName,
                oldScore,
                newScore,
                reason ?: ""
            )
        }.thenApply {
            // Update local cache
            val updatedRecord = currentRecord.copy(
                trustScore = newScore,
                playerName = targetName,
                updatedAt = Instant.now()
            )
            trustRecords[targetUuid] = updatedRecord
            
            true
        }.exceptionally { false }
    }
    
    /**
     * Get trust history for a player
     */
    fun getTrustHistory(playerUuid: UUID): CompletableFuture<List<TrustHistory>> {
        return databaseManager.executeQuery(
            "SELECT * FROM trust_history WHERE target_uuid = ? ORDER BY change_time DESC",
            arrayOf(playerUuid.toString())
        ) { rs ->
            TrustHistory(
                id = rs.getInt("id"),
                targetUuid = UUID.fromString(rs.getString("target_uuid")),
                targetName = rs.getString("target_name"),
                changerUuid = UUID.fromString(rs.getString("changer_uuid")),
                changerName = rs.getString("changer_name"),
                oldScore = rs.getInt("old_score"),
                newScore = rs.getInt("new_score"),
                reason = rs.getString("reason"),
                changeTime = Instant.parse(rs.getString("change_time"))
            )
        }
    }
    
    /**
     * Open the trust GUI for a player
     */
    fun openTrustGUI(player: Player, targetName: String) {
        val targetPlayer = Bukkit.getPlayer(targetName)
        val targetUuid = targetPlayer?.uniqueId
        
        if (targetUuid == null) {
            player.sendMessage(
                Component.text("Player '$targetName' not found.")
                    .color(NamedTextColor.RED)
            )
            return
        }
        
        val trustRecord = getTrustRecord(targetUuid)
        if (trustRecord == null) {
            createTrustRecord(targetUuid, targetName, config.startingTrust).thenAccept {
                openTrustGUI(player, targetName)
            }
            return
        }
        
        val inventory = Bukkit.createInventory(
            null,
            27,
            Component.text("Trust Manager: $targetName")
        )
        
        // Add trust info
        inventory.setItem(13, createTrustInfoItem(trustRecord))
        
        // Add increase/decrease buttons
        inventory.setItem(11, createIncreaseButton(trustRecord))
        inventory.setItem(15, createDecreaseButton(trustRecord))
        
        player.openInventory(inventory)
        
        // Store the target UUID for later use
        player.persistentDataContainer.set(
            org.bukkit.NamespacedKey(plugin, "trust_target"),
            org.bukkit.persistence.PersistentDataType.STRING,
            targetUuid.toString()
        )
    }
    
    /**
     * Create trust info item
     */
    private fun createTrustInfoItem(trustRecord: TrustRecord): ItemStack {
        val item = ItemStack(Material.PAPER)
        val meta = item.itemMeta ?: return item
        
        val trustColor = when {
            trustRecord.trustScore >= 50 -> NamedTextColor.GREEN
            trustRecord.trustScore >= 0 -> NamedTextColor.YELLOW
            trustRecord.trustScore >= -50 -> NamedTextColor.GOLD
            else -> NamedTextColor.RED
        }
        
        meta.displayName(
            Component.text("Current Trust: %trust%")
                .color(trustColor)
                .decoration(TextDecoration.BOLD, true)
        )
        
        val lore = listOf(
            Component.text("Player: ${trustRecord.playerName}")
                .color(NamedTextColor.GRAY),
            Component.text("Score: ${trustRecord.trustScore}")
                .color(trustColor),
            Component.empty(),
            Component.text("Positive = Trustworthy")
                .color(NamedTextColor.GREEN),
            Component.text("Negative = Dangerous")
                .color(NamedTextColor.RED),
            Component.empty(),
            Component.text("Last updated: ${formatTimeAgo(trustRecord.updatedAt)}")
                .color(NamedTextColor.DARK_GRAY)
        )
        
        meta.lore(lore)
        item.itemMeta = meta
        return item
    }
    
    /**
     * Create increase trust button
     */
    private fun createIncreaseButton(trustRecord: TrustRecord): ItemStack {
        val item = ItemStack(Material.GREEN_WOOL)
        val meta = item.itemMeta ?: return item
        
        meta.displayName(
            Component.text("Increase Trust (+10)")
                .color(NamedTextColor.GREEN)
                .decoration(TextDecoration.BOLD, true)
        )
        
        meta.lore(listOf(
            Component.text("Click to increase trust score")
                .color(NamedTextColor.YELLOW),
            Component.text("You will be asked for a reason")
                .color(NamedTextColor.GRAY)
        ))
        
        item.itemMeta = meta
        return item
    }
    
    /**
     * Create decrease trust button
     */
    private fun createDecreaseButton(trustRecord: TrustRecord): ItemStack {
        val item = ItemStack(Material.RED_WOOL)
        val meta = item.itemMeta ?: return item
        
        meta.displayName(
            Component.text("Decrease Trust (-10)")
                .color(NamedTextColor.RED)
                .decoration(TextDecoration.BOLD, true)
        )
        
        meta.lore(listOf(
            Component.text("Click to decrease trust score")
                .color(NamedTextColor.YELLOW),
            Component.text("You will be asked for a reason")
                .color(NamedTextColor.GRAY)
        ))
        
        item.itemMeta = meta
        return item
    }
    
    /**
     * Process trust change request
     */
    fun processTrustChange(player: Player, action: String) {
        val targetUuidString = player.persistentDataContainer.get(
            org.bukkit.NamespacedKey(plugin, "trust_target"),
            org.bukkit.persistence.PersistentDataType.STRING
        ) ?: return
        
        val targetUuid = UUID.fromString(targetUuidString)
        val targetPlayer = Bukkit.getPlayer(targetUuid)
        val targetName = targetPlayer?.name ?: "Unknown"
        
        player.closeInventory()
        
        // Ask for reason
        player.sendMessage(
            Component.text("Please enter the reason for this trust change:")
                .color(NamedTextColor.YELLOW)
        )
        
        player.sendMessage(
            Component.text("Type your reason in chat, or 'cancel' to abort.")
                .color(NamedTextColor.GRAY)
        )
        
        // Store the pending action
        player.persistentDataContainer.set(
            org.bukkit.NamespacedKey(plugin, "trust_action"),
            org.bukkit.persistence.PersistentDataType.STRING,
            action
        )
        
        player.persistentDataContainer.set(
            org.bukkit.NamespacedKey(plugin, "trust_target"),
            org.bukkit.persistence.PersistentDataType.STRING,
            targetUuid.toString()
        )
    }
    
    /**
     * Handle trust reason input
     */
    fun handleTrustReason(player: Player, reason: String) {
        val action = player.persistentDataContainer.get(
            org.bukkit.NamespacedKey(plugin, "trust_action"),
            org.bukkit.persistence.PersistentDataType.STRING
        ) ?: return
        
        val targetUuidString = player.persistentDataContainer.get(
            org.bukkit.NamespacedKey(plugin, "trust_target"),
            org.bukkit.persistence.PersistentDataType.STRING
        ) ?: return
        
        val targetUuid = UUID.fromString(targetUuidString)
        val targetPlayer = Bukkit.getPlayer(targetUuid)
        val targetName = targetPlayer?.name ?: "Unknown"
        
        val currentRecord = getTrustRecord(targetUuid)
        if (currentRecord == null) {
            player.sendMessage(
                Component.text("Trust record not found.")
                    .color(NamedTextColor.RED)
            )
            return
        }
        
        val scoreChange = when (action) {
            "increase" -> 10
            "decrease" -> -10
            else -> 0
        }
        
        val newScore = currentRecord.trustScore + scoreChange
        
        updateTrustScore(
            targetUuid,
            targetName,
            player.uniqueId,
            player.name,
            newScore,
            reason.ifBlank { "No reason provided" }
        ).thenAccept { success ->
            if (success) {
                player.sendMessage(
                    Component.text("Trust score updated successfully!")
                        .color(NamedTextColor.GREEN)
                )
                
                player.sendMessage(
                    Component.text("$targetName's trust score is now $newScore")
                        .color(NamedTextColor.YELLOW)
                )
            } else {
                player.sendMessage(
                    Component.text("Failed to update trust score.")
                        .color(NamedTextColor.RED)
                )
            }
            
            // Clear pending data
            player.persistentDataContainer.remove(
                org.bukkit.NamespacedKey(plugin, "trust_action")
            )
            player.persistentDataContainer.remove(
                org.bukkit.NamespacedKey(plugin, "trust_target")
            )
        }
    }
    
    /**
     * Format time ago
     */
    private fun formatTimeAgo(instant: Instant): String {
        val now = Instant.now()
        val seconds = now.epochSecond - instant.epochSecond
        
        return when {
            seconds < 60 -> "${seconds}s ago"
            seconds < 3600 -> "${seconds / 60}m ago"
            seconds < 86400 -> "${seconds / 3600}h ago"
            else -> "${seconds / 86400}d ago"
        }
    }
}
