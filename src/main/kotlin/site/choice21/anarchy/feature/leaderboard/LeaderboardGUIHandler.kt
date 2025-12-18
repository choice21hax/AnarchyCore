package site.choice21.anarchy.feature.leaderboard

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.ItemMeta
import org.bukkit.plugin.java.JavaPlugin
import site.choice21.anarchy.feature.stats.StatsManager

/**
 * GUI handler for the leaderboard system
 */
class LeaderboardGUIHandler(
    private val plugin: JavaPlugin,
    private val statsManager: StatsManager
) : Listener {
    
    /**
     * Open the main leaderboard menu
     */
    fun openLeaderboardMenu(player: Player) {
        val inventory = Bukkit.createInventory(null, 27, Component.text("Leaderboard Menu"))
        
        // Personal Stats Button
        val personalStatsItem = createItem(
            Material.PLAYER_HEAD,
            Component.text("Your Statistics", NamedTextColor.GOLD),
            listOf(
                Component.text("Click to view your personal stats", NamedTextColor.GRAY),
                Component.text("Kills, deaths, KDR, and more!", NamedTextColor.GRAY)
            )
        )
        inventory.setItem(11, personalStatsItem)
        
        // Top Players Button
        val topPlayersItem = createItem(
            Material.DIAMOND_SWORD,
            Component.text("Top Players", NamedTextColor.AQUA),
            listOf(
                Component.text("View the best players in all categories", NamedTextColor.GRAY),
                Component.text("Kills, KDR, Killstreaks, Playtime", NamedTextColor.GRAY)
            )
        )
        inventory.setItem(15, topPlayersItem)
        
        // Decorative items
        val borderItem = createItem(
            Material.GRAY_STAINED_GLASS_PANE,
            Component.text("", NamedTextColor.BLACK),
            emptyList()
        )
        
        // Fill borders
        for (i in 0..8) inventory.setItem(i, borderItem)
        for (i in 18..26) inventory.setItem(i, borderItem)
        inventory.setItem(9, borderItem)
        inventory.setItem(17, borderItem)
        
        player.openInventory(inventory)
    }
    
    /**
     * Open personal stats GUI
     */
    fun openPersonalStats(player: Player) {
        val stats = statsManager.getPlayerStats(player.uniqueId)
        val inventory = Bukkit.createInventory(null, 54, Component.text("Your Statistics"))
        
        if (stats != null) {
            // Kills
            val killsItem = createItem(
                Material.DIAMOND_SWORD,
                Component.text("Kills", NamedTextColor.GREEN),
                listOf(
                    Component.text("Total kills: ${stats.kills}", NamedTextColor.WHITE),
                    Component.text("Last victim: ${stats.lastVictim ?: "None"}", NamedTextColor.GRAY)
                )
            )
            inventory.setItem(10, killsItem)
            
            // Deaths
            val deathsItem = createItem(
                Material.SKELETON_SKULL,
                Component.text("Deaths", NamedTextColor.RED),
                listOf(
                    Component.text("Total deaths: ${stats.deaths}", NamedTextColor.WHITE),
                    Component.text("Last killer: ${stats.lastKiller ?: "None"}", NamedTextColor.GRAY)
                )
            )
            inventory.setItem(12, deathsItem)
            
            // KDR
            val kdr = statsManager.getKDR(player.uniqueId)
            val kdrItem = createItem(
                Material.GOLDEN_APPLE,
                Component.text("K/D Ratio", NamedTextColor.YELLOW),
                listOf(
                    Component.text(String.format("%.2f", kdr), NamedTextColor.WHITE),
                    Component.text("Kills ÷ Deaths", NamedTextColor.GRAY)
                )
            )
            inventory.setItem(14, kdrItem)
            
            // Current Killstreak
            val killstreakItem = createItem(
                Material.BLAZE_POWDER,
                Component.text("Current Killstreak", NamedTextColor.LIGHT_PURPLE),
                listOf(
                    Component.text("Current: ${stats.currentKillstreak}", NamedTextColor.WHITE),
                    Component.text("Best: ${stats.highestKillstreak}", NamedTextColor.GRAY)
                )
            )
            inventory.setItem(16, killstreakItem)
            
            // Playtime
            val playtimeItem = createItem(
                Material.CLOCK,
                Component.text("Playtime", NamedTextColor.AQUA),
                listOf(
                    Component.text(statsManager.getFormattedPlaytime(player.uniqueId), NamedTextColor.WHITE),
                    Component.text("Total time played", NamedTextColor.GRAY)
                )
            )
            inventory.setItem(28, playtimeItem)
            
            // Back button
            val backItem = createItem(
                Material.ARROW,
                Component.text("Back", NamedTextColor.RED),
                listOf(Component.text("Return to main menu", NamedTextColor.GRAY))
            )
            inventory.setItem(45, backItem)
        } else {
            // No stats found
            val noStatsItem = createItem(
                Material.BARRIER,
                Component.text("No Statistics Found", NamedTextColor.RED),
                listOf(
                    Component.text("Play for a while and check back!", NamedTextColor.GRAY),
                    Component.text("Stats are tracked automatically", NamedTextColor.GRAY)
                )
            )
            inventory.setItem(22, noStatsItem)
            
            // Back button
            val backItem = createItem(
                Material.ARROW,
                Component.text("Back", NamedTextColor.RED),
                listOf(Component.text("Return to main menu", NamedTextColor.GRAY))
            )
            inventory.setItem(45, backItem)
        }
        
        player.openInventory(inventory)
    }
    
    /**
     * Open top players GUI
     */
    fun openTopPlayers(player: Player) {
        val inventory = Bukkit.createInventory(null, 54, Component.text("Top Players"))
        
        // Top Kills
        val topKills = statsManager.getTopPlayersByKills(5)
        val killsItem = createLeaderboardItem(
            Material.DIAMOND_SWORD,
            Component.text("Top Kills", NamedTextColor.GREEN),
            topKills.mapIndexed { index, stats ->
                Component.text("${index + 1}. ${stats.playerName}: ${stats.kills}", NamedTextColor.WHITE)
            }
        )
        inventory.setItem(10, killsItem)
        
        // Top KDR
        val topKDR = statsManager.getTopPlayersByKDR(5)
        val kdrItem = createLeaderboardItem(
            Material.GOLDEN_APPLE,
            Component.text("Top K/D Ratio", NamedTextColor.YELLOW),
            topKDR.mapIndexed { index, stats ->
                val kdr = statsManager.getKDR(stats.playerUuid)
                Component.text("${index + 1}. ${stats.playerName}: ${String.format("%.2f", kdr)}", NamedTextColor.WHITE)
            }
        )
        inventory.setItem(12, kdrItem)
        
        // Top Killstreaks
        val topKillstreaks = statsManager.getTopPlayersByKillstreak(5)
        val killstreakItem = createLeaderboardItem(
            Material.BLAZE_POWDER,
            Component.text("Top Killstreaks", NamedTextColor.LIGHT_PURPLE),
            topKillstreaks.mapIndexed { index, stats ->
                Component.text("${index + 1}. ${stats.playerName}: ${stats.highestKillstreak}", NamedTextColor.WHITE)
            }
        )
        inventory.setItem(14, killstreakItem)
        
        // Top Playtime
        val topPlaytime = statsManager.getTopPlayersByPlaytime(5)
        val playtimeItem = createLeaderboardItem(
            Material.CLOCK,
            Component.text("Top Playtime", NamedTextColor.AQUA),
            topPlaytime.mapIndexed { index, stats ->
                Component.text("${index + 1}. ${stats.playerName}: ${statsManager.getFormattedPlaytime(stats.playerUuid)}", NamedTextColor.WHITE)
            }
        )
        inventory.setItem(16, playtimeItem)
        
        // Back button
        val backItem = createItem(
            Material.ARROW,
            Component.text("Back", NamedTextColor.RED),
            listOf(Component.text("Return to main menu", NamedTextColor.GRAY))
        )
        inventory.setItem(45, backItem)
        
        player.openInventory(inventory)
    }
    
    /**
     * Handle inventory clicks
     */
    @EventHandler
    fun onInventoryClick(event: InventoryClickEvent) {
        val title = event.view.title().toString()
        if (title.contains("Leaderboard") || title.contains("Statistics") || title.contains("Top Players")) {
            event.isCancelled = true
            
            val player = event.whoClicked as? Player ?: return
            val clickedItem = event.currentItem ?: return
            
            // Use Folia scheduler to prevent potential lag from GUI operations
            plugin.server.globalRegionScheduler.execute(plugin) {
                when (clickedItem.type) {
                    Material.PLAYER_HEAD -> {
                        if (event.slot == 11 && title.contains("Menu")) {
                            openPersonalStats(player)
                        }
                    }
                    
                    Material.DIAMOND_SWORD -> {
                        if (event.slot == 15 && title.contains("Menu")) {
                            openTopPlayers(player)
                        }
                    }
                    
                    Material.ARROW -> {
                        if (event.slot == 45) {
                            // Back button should work from any GUI
                            openLeaderboardMenu(player)
                        }
                    }
                    
                    else -> {}
                }
            }
        }
    }
    
    /**
     * Create an item with name and lore
     */
    private fun createItem(
        material: Material,
        name: Component,
        lore: List<Component>
    ): ItemStack {
        val item = ItemStack(material)
        val meta = item.itemMeta ?: return item
        
        meta.displayName(name)
        meta.lore(lore)
        item.itemMeta = meta
        
        return item
    }
    
    /**
     * Create a leaderboard item with multiple lines
     */
    private fun createLeaderboardItem(
        material: Material,
        name: Component,
        lines: List<Component>
    ): ItemStack {
        val item = ItemStack(material)
        val meta = item.itemMeta ?: return item
        
        meta.displayName(name)
        meta.lore(lines)
        item.itemMeta = meta
        
        return item
    }
}
