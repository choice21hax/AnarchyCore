package site.choice21.anarchy.feature.bloodstains

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.java.JavaPlugin
import site.choice21.anarchy.config.BloodstainConfig
import site.choice21.anarchy.database.DatabaseManager
import java.time.Instant
import java.util.*
import java.util.concurrent.CompletableFuture

/**
 * Manager for bloodstains feature
 * 
 * @property plugin The plugin instance
 * @property databaseManager The database manager
 * @property config The bloodstain configuration
 */
class BloodstainManager(
    private val plugin: JavaPlugin,
    private val databaseManager: DatabaseManager,
    private val config: BloodstainConfig
) : Listener {
    
    private val activeBloodstains = mutableMapOf<Int, Bloodstain>()
    
    init {
        // Load existing bloodstains from database
        loadBloodstains()
    }
    
    /**
     * Load all uncleaned bloodstains from database
     */
    private fun loadBloodstains() {
        databaseManager.executeQuery(
            "SELECT * FROM bloodstains WHERE cleaned = FALSE",
            emptyArray()
        ) { rs ->
            val location = Location(
                Bukkit.getWorld(rs.getString("world"))!!,
                rs.getDouble("x"),
                rs.getDouble("y"),
                rs.getDouble("z")
            )
            
            Bloodstain(
                id = rs.getInt("id"),
                victimUuid = UUID.fromString(rs.getString("victim_uuid")),
                victimName = rs.getString("victim_name"),
                killerUuid = rs.getString("killer_uuid")?.let { UUID.fromString(it) },
                killerName = rs.getString("killer_name"),
                location = location,
                material = Material.valueOf(rs.getString("material")),
                inventory = rs.getString("inventory"),
                deathTime = Instant.parse(rs.getString("death_time")),
                cleaned = rs.getBoolean("cleaned")
            )
        }.thenAccept { bloodstains ->
            bloodstains.forEach { bloodstain ->
                activeBloodstains[bloodstain.id!!] = bloodstain
                placeBloodstainBlock(bloodstain)
            }
            plugin.logger.info("Loaded ${bloodstains.size} bloodstains from database")
        }
    }
    
    /**
     * Handle player death event
     */
    @EventHandler(priority = EventPriority.MONITOR)
    fun onPlayerDeath(event: PlayerDeathEvent) {
        if (!config.enabled) return
        if (event.isCancelled) return // Don't create bloodstain if death was cancelled
        
        val victim = event.entity
        val killer = victim.killer
        
        plugin.logger.info("Bloodstain: Player ${victim.name} died at ${victim.location}, creating bloodstain...")
        
        // Serialize inventory
        val inventoryData = serializeInventory(victim.inventory.contents)
        
        // Create bloodstain
        val bloodstain = Bloodstain(
            victimUuid = victim.uniqueId,
            victimName = victim.name,
            killerUuid = killer?.uniqueId,
            killerName = killer?.name,
            location = victim.location,
            material = config.material,
            inventory = inventoryData
        )
        
        // Save to database
        saveBloodstain(bloodstain).thenAccept { id ->
            val savedBloodstain = bloodstain.copy(id = id)
            activeBloodstains[id] = savedBloodstain
            placeBloodstainBlock(savedBloodstain)
        }
    }
    
    /**
     * Handle player interaction with bloodstains
     */
    @EventHandler
    fun onPlayerInteract(event: PlayerInteractEvent) {
        if (!config.enabled || !config.cleanable) return
        if (!event.hasBlock()) return
        
        val clickedBlock = event.clickedBlock ?: return
        val bloodstain = findBloodstainAt(clickedBlock.location) ?: return
        
        event.isCancelled = true
        
        if (clickedBlock.type == config.material) {
            // Open GUI
            openBloodstainGUI(event.player, bloodstain)
        }
    }
    
    /**
     * Save a bloodstain to the database
     */
    private fun saveBloodstain(bloodstain: Bloodstain): CompletableFuture<Int> {
        return databaseManager.executeUpdate(
            """
            INSERT INTO bloodstains 
            (victim_uuid, victim_name, killer_uuid, killer_name, world, x, y, z, material, inventory, death_time, cleaned)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            bloodstain.victimUuid.toString(),
            bloodstain.victimName,
            bloodstain.killerUuid?.toString() ?: "",
            bloodstain.killerName ?: "",
            bloodstain.location.world?.name ?: "",
            bloodstain.location.x,
            bloodstain.location.y,
            bloodstain.location.z,
            bloodstain.material.name,
            bloodstain.inventory,
            bloodstain.deathTime.toString(),
            bloodstain.cleaned
        ).thenApply {
            // Get the generated ID
            databaseManager.executeQuerySingle(
                "SELECT last_insert_rowid() as id",
                emptyArray()
            ) { rs -> rs.getInt("id") }.get()
        }
    }
    
    /**
     * Place a bloodstain block in the world
     */
    private fun placeBloodstainBlock(bloodstain: Bloodstain) {
        val location = bloodstain.location
        val block = location.block
        
        plugin.logger.info("Attempting to place bloodstain block at ${location.world?.name} ${location.blockX}, ${location.blockY}, ${location.blockZ} - current block: ${block.type}")
        
        // Try to place bloodstain - be more aggressive about placement
        val canPlace = block.type.isAir || 
                      block.type == Material.AIR || 
                      block.type == Material.CAVE_AIR || 
                      block.type == Material.VOID_AIR ||
                      block.type == Material.SHORT_GRASS ||
                      block.type == Material.TALL_GRASS ||
                      block.type == Material.SEAGRASS ||
                      block.type == Material.TALL_SEAGRASS ||
                      block.type == Material.FERN ||
                      block.type == Material.LARGE_FERN ||
                      block.type == Material.DEAD_BUSH ||
                      block.type == Material.WATER ||
                      block.type.name.contains("CORAL") ||
                      block.type.name.contains("KELP") ||
                      block.type == Material.SNOW ||
                      block.type == Material.VINE ||
                      block.type.name.contains("LEAVES")
        
        if (canPlace) {
            block.type = bloodstain.material
            plugin.logger.info("Placed bloodstain at ${location.world?.name} ${location.blockX}, ${location.blockY}, ${location.blockZ}")
        } else {
            // Try to place on top of the block if it's solid
            val above = location.clone().add(0.0, 1.0, 0.0).block
            if (above.type.isAir || above.type == Material.AIR) {
                above.type = bloodstain.material
                plugin.logger.info("Placed bloodstain above at ${location.world?.name} ${above.location.blockX}, ${above.location.blockY}, ${above.location.blockZ}")
            } else {
                plugin.logger.warning("Could not place bloodstain at ${location.world?.name} ${location.blockX}, ${location.blockY}, ${location.blockZ} - block is ${block.type}")
            }
        }
    }
    
    /**
     * Find a bloodstain at a specific location
     */
    private fun findBloodstainAt(location: Location): Bloodstain? {
        return activeBloodstains.values.find { bloodstain ->
            bloodstain.location.blockX == location.blockX &&
            bloodstain.location.blockY == location.blockY &&
            bloodstain.location.blockZ == location.blockZ &&
            bloodstain.location.world?.name == location.world?.name
        }
    }
    
    /**
     * Open the bloodstain GUI for a player
     */
    private fun openBloodstainGUI(player: Player, bloodstain: Bloodstain) {
        val inventory = Bukkit.createInventory(
            null,
            54,
            Component.text("Bloodstain Info").color(NamedTextColor.DARK_RED)
        )
        
        // Add info items
        addInfoItem(inventory, 4, createVictimInfo(bloodstain))
        addInfoItem(inventory, 13, createKillerInfo(bloodstain))
        addInfoItem(inventory, 22, createTimeInfo(bloodstain))
        
        // Add clean button
        if (config.cleanable) {
            inventory.setItem(40, createCleanButton(bloodstain))
        }
        
        // Add inventory preview
        try {
            val items = deserializeInventory(bloodstain.inventory)
            items.forEachIndexed { index, item ->
                if (item != null && index < 27) { // First row for victim items
                    inventory.setItem(index + 27, item)
                }
            }
        } catch (e: Exception) {
            plugin.logger.warning("Failed to deserialize inventory for bloodstain ${bloodstain.id}: ${e.message}")
        }
        
        player.openInventory(inventory)
    }
    
    /**
     * Create victim info item
     */
    private fun createVictimInfo(bloodstain: Bloodstain): ItemStack {
        val item = ItemStack(Material.PLAYER_HEAD)
        val meta = item.itemMeta ?: return item
        
        meta.displayName(
            Component.text("Victim: ${bloodstain.victimName}")
                .color(NamedTextColor.RED)
                .decoration(TextDecoration.ITALIC, false)
        )
        
        val lore = listOf(
            Component.text("UUID: ${bloodstain.victimUuid}")
                .color(NamedTextColor.GRAY),
            Component.empty(),
            Component.text("This player died here.")
                .color(NamedTextColor.YELLOW)
        )
        
        meta.lore(lore)
        item.itemMeta = meta
        return item
    }
    
    /**
     * Create killer info item
     */
    private fun createKillerInfo(bloodstain: Bloodstain): ItemStack {
        val item = if (bloodstain.killerUuid != null) {
            ItemStack(Material.IRON_SWORD)
        } else {
            ItemStack(Material.BARRIER)
        }
        
        val meta = item.itemMeta ?: return item
        
        if (bloodstain.killerName != null) {
            val hiddenName = hideName(bloodstain.killerName)
            meta.displayName(
                Component.text("Killer: $hiddenName")
                    .color(NamedTextColor.DARK_PURPLE)
                    .decoration(TextDecoration.ITALIC, false)
            )
            
            val lore = listOf(
                Component.text("UUID: ${bloodstain.killerUuid}")
                    .color(NamedTextColor.GRAY),
                Component.empty(),
                Component.text("Name hidden by invisibility effect")
                    .color(NamedTextColor.LIGHT_PURPLE)
            )
            
            meta.lore(lore)
        } else {
            meta.displayName(
                Component.text("Unknown Killer")
                    .color(NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false)
            )
            
            meta.lore(listOf(
                Component.text("No killer identified")
                    .color(NamedTextColor.GRAY)
            ))
        }
        
        item.itemMeta = meta
        return item
    }
    
    /**
     * Create time info item
     */
    private fun createTimeInfo(bloodstain: Bloodstain): ItemStack {
        val item = ItemStack(Material.CLOCK)
        val meta = item.itemMeta ?: return item
        
        val timeAgo = formatTimeAgo(bloodstain.deathTime)
        
        meta.displayName(
            Component.text("Death Time")
                .color(NamedTextColor.BLUE)
                .decoration(TextDecoration.ITALIC, false)
        )
        
        val lore = listOf(
            Component.text("$timeAgo")
                .color(NamedTextColor.YELLOW),
            Component.text(bloodstain.deathTime.toString())
                .color(NamedTextColor.GRAY)
        )
        
        meta.lore(lore)
        item.itemMeta = meta
        return item
    }
    
    /**
     * Create clean button
     */
    private fun createCleanButton(bloodstain: Bloodstain): ItemStack {
        val item = ItemStack(Material.SPONGE)
        val meta = item.itemMeta ?: return item
        
        meta.displayName(
            Component.text("Clean Bloodstain")
                .color(NamedTextColor.GREEN)
                .decoration(TextDecoration.BOLD, true)
        )
        
        meta.lore(listOf(
            Component.text("Click to remove this bloodstain")
                .color(NamedTextColor.YELLOW),
            Component.text("from the world permanently.")
                .color(NamedTextColor.YELLOW)
        ))
        
        item.itemMeta = meta
        return item
    }
    
    /**
     * Add an info item to the inventory
     */
    private fun addInfoItem(inventory: org.bukkit.inventory.Inventory, slot: Int, item: ItemStack) {
        inventory.setItem(slot, item)
    }
    
    /**
     * Clean a bloodstain
     */
    fun cleanBloodstain(bloodstain: Bloodstain): CompletableFuture<Boolean> {
        return databaseManager.executeUpdate(
            "UPDATE bloodstains SET cleaned = TRUE WHERE id = ?",
            bloodstain.id ?: 0
        ).thenApply {
            // Remove from active bloodstains
            if (bloodstain.id != null) {
                activeBloodstains.remove(bloodstain.id)
            }
            
            // Remove block from world
            bloodstain.location.block.type = Material.AIR
            
            true
        }.exceptionally { false }
    }
    
    /**
     * Serialize inventory to string
     */
    private fun serializeInventory(contents: Array<ItemStack?>): String {
        // Simple serialization - in production, use a proper format like JSON
        return contents.joinToString(";") { item ->
            if (item == null) "null"
            else "${item.type.name}:${item.amount}"
        }
    }
    
    /**
     * Deserialize inventory from string
     */
    private fun deserializeInventory(data: String): Array<ItemStack?> {
        val parts = data.split(";")
        return Array(parts.size) { index ->
            val part = parts[index]
            if (part == "null") null
            else {
                val itemParts = part.split(":")
                try {
                    val material = Material.valueOf(itemParts[0])
                    val amount = if (itemParts.size > 1) itemParts[1].toInt() else 1
                    ItemStack(material, amount)
                } catch (e: Exception) {
                    null
                }
            }
        }
    }
    
    /**
     * Hide a name using random characters and symbols
     */
    private fun hideName(name: String): String {
        val randomChars = "?!@#$%^&*()_+-=[]{}|;:,.<>?"
        return name.map { 
            if (it.isLetterOrDigit()) randomChars.random() 
            else it 
        }.joinToString("")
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
