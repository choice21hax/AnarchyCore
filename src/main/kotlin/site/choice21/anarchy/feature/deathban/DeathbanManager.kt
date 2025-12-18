package site.choice21.anarchy.feature.deathban

import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.PlayerDeathEvent
import site.choice21.anarchy.AnarchyCore
import site.choice21.anarchy.config.DeathbanConfig
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class DeathbanManager(private val plugin: AnarchyCore, private val config: DeathbanConfig) : Listener {
    private val deathCounts = ConcurrentHashMap<UUID, Int>()
    
    @EventHandler
    fun onPlayerDeath(event: PlayerDeathEvent) {
        val player = event.entity
        val uuid = player.uniqueId
        
        // Skip if player has bypass permission
        if (player.hasPermission("anarchycore.deathban.bypass")) {
            if (player.isOp) {
                player.sendMessage("§6[AnarchyCore] §cYou would have been deathbanned, but you have bypass permission.")
            }
            return
        }
        
        // Skip ops if deathbanops is false
        if (player.isOp && !config.deathbanops) {
            player.sendMessage("§6[AnarchyCore] §cYou would have been deathbanned, but ops are excluded.")
            return
        }
        
        val deaths = deathCounts.getOrPut(uuid) { 0 } + 1
        
        if (deaths >= config.deathtillban) {
            // Execute the ban command - don't send message to player since they'll be banned
            val banCommand = config.deathcmd
                .replace("{player}", player.name)
                .replace("{duration}", "${config.deathtime}m")
            
            // Use Folia's global region scheduler for immediate execution
            plugin.server.globalRegionScheduler.execute(plugin) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), banCommand)
            }
            
            // Reset death count
            deathCounts.remove(uuid)
        } else {
            deathCounts[uuid] = deaths
            player.sendMessage("§6[AnarchyCore] §cWarning: You will be banned after ${config.deathtillban - deaths} more death(s). Current deaths: $deaths")
        }
    }
    
    fun getDeathCount(player: Player): Int {
        return deathCounts.getOrDefault(player.uniqueId, 0)
    }
    
    fun resetDeathCount(player: Player) {
        deathCounts.remove(player.uniqueId)
    }
}
