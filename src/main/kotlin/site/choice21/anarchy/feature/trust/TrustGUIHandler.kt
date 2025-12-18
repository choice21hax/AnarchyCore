package site.choice21.anarchy.feature.trust

import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.player.AsyncPlayerChatEvent
import org.bukkit.plugin.java.JavaPlugin

/**
 * Handles inventory clicks and chat events for trust system
 * 
 * @property plugin The plugin instance
 * @property trustManager The trust manager
 */
class TrustGUIHandler(
    private val plugin: JavaPlugin,
    private val trustManager: TrustManager
) : Listener {
    
    private val awaitingReason = mutableSetOf<org.bukkit.entity.Player>()
    
    @EventHandler
    fun onInventoryClick(event: InventoryClickEvent) {
        val inventory = event.inventory
        
        // Check if this is a trust GUI by checking inventory size
        if (inventory.size != 27) return
        
        event.isCancelled = true
        
        val player = event.whoClicked as? org.bukkit.entity.Player ?: return
        val clickedSlot = event.slot
        
        when (clickedSlot) {
            11 -> { // Increase button
                trustManager.processTrustChange(player, "increase")
                awaitingReason.add(player)
            }
            15 -> { // Decrease button
                trustManager.processTrustChange(player, "decrease")
                awaitingReason.add(player)
            }
        }
    }
    
    @EventHandler
    fun onPlayerChat(event: AsyncPlayerChatEvent) {
        val player = event.player
        
        if (awaitingReason.contains(player)) {
            event.isCancelled = true
            
            val message = event.message
            
            if (message.lowercase() == "cancel") {
                awaitingReason.remove(player)
                player.sendMessage(
                    net.kyori.adventure.text.Component.text("Trust change cancelled.")
                        .color(net.kyori.adventure.text.format.NamedTextColor.GRAY)
                )
                return
            }
            
            // Process the trust change with the reason
            trustManager.handleTrustReason(player, message)
            awaitingReason.remove(player)
        }
    }
}
