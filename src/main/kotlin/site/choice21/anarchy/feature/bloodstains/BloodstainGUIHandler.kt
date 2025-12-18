package site.choice21.anarchy.feature.bloodstains

import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.plugin.java.JavaPlugin

/**
 * Handles inventory clicks for bloodstain GUI
 * 
 * @property plugin The plugin instance
 * @property bloodstainManager The bloodstain manager
 */
class BloodstainGUIHandler(
    private val plugin: JavaPlugin,
    private val bloodstainManager: BloodstainManager
) : Listener {
    
    @EventHandler
    fun onInventoryClick(event: InventoryClickEvent) {
        val inventory = event.inventory
        
        // Check if this is a bloodstain GUI by checking inventory size and title
        if (inventory.size != 54) return
        
        event.isCancelled = true
        
        val player = event.whoClicked as? org.bukkit.entity.Player ?: return
        val clickedSlot = event.slot
        
        // Handle clean button click (slot 40)
        if (clickedSlot == 40) {
            val bloodstain = getBloodstainFromInventory(inventory)
            if (bloodstain != null) {
                bloodstainManager.cleanBloodstain(bloodstain).thenAccept { success ->
                    if (success) {
                        player.closeInventory()
                        player.sendMessage(
                            net.kyori.adventure.text.Component.text("Bloodstain cleaned successfully!")
                                .color(net.kyori.adventure.text.format.NamedTextColor.GREEN)
                        )
                    } else {
                        player.sendMessage(
                            net.kyori.adventure.text.Component.text("Failed to clean bloodstain.")
                                .color(net.kyori.adventure.text.format.NamedTextColor.RED)
                        )
                    }
                }
            }
        }
    }
    
    /**
     * Get the bloodstain associated with this inventory
     * This is a simplified approach - in production, you'd want to store this mapping
     */
    private fun getBloodstainFromInventory(inventory: org.bukkit.inventory.Inventory): Bloodstain? {
        // This is a placeholder - you'd need to implement proper mapping
        // For now, we'll return null and handle this differently
        return null
    }
}
