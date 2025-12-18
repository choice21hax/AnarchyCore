package site.choice21.anarchy.feature.placeholders

import org.bukkit.Bukkit
import org.bukkit.entity.Player
import site.choice21.anarchy.AnarchyCore
import site.choice21.anarchy.feature.deathban.DeathbanManager
import site.choice21.anarchy.feature.stats.StatsManager
import site.choice21.anarchy.feature.trust.TrustManager
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Manager for placeholder replacements
 */
class PlaceholderManager(
    private val plugin: AnarchyCore,
    private val trustManager: TrustManager?,
    private val deathbanManager: DeathbanManager?,
    private val statsManager: StatsManager
) {
    
    /**
     * Replace placeholders in a message for a specific player
     */
    fun replacePlaceholders(message: String, player: Player): String {
        var result = message
        
        // Trust placeholders
        if (trustManager != null) {
            result = result.replace("%trust%", getTrustValue(player.uniqueId))
            result = result.replace("%trust_color%", getTrustColor(player.uniqueId))
            result = result.replace("%trust_level%", getTrustLevel(player.uniqueId))
        } else {
            result = result.replace("%trust%", "N/A")
                .replace("%trust_color%", "")
                .replace("%trust_level%", "N/A")
        }
        
        // Deathban placeholders
        if (deathbanManager != null) {
            result = result.replace("%deathban_deaths%", getDeathbanDeaths(player.uniqueId))
            result = result.replace("%deathban_threshold%", getDeathbanThreshold())
        } else {
            result = result.replace("%deathban_deaths%", "N/A")
                .replace("%deathban_threshold%", "N/A")
        }
        
        // Stats placeholders
        result = result.replace("%kills%", getKills(player.uniqueId))
        result = result.replace("%deaths%", getDeaths(player.uniqueId))
        result = result.replace("%kdr%", getKDR(player.uniqueId))
        result = result.replace("%killstreak%", getKillstreak(player.uniqueId))
        result = result.replace("%highest_killstreak%", getHighestKillstreak(player.uniqueId))
        result = result.replace("%last_victim%", getLastVictim(player.uniqueId))
        result = result.replace("%playtime%", getPlaytime(player.uniqueId))
        
        return result
    }
    
    /**
     * Get trust value
     */
    private fun getTrustValue(uuid: java.util.UUID): String {
        return trustManager?.getTrustScore(uuid)?.toString() ?: "0"
    }
    
    /**
     * Get trust color based on trust level
     */
    private fun getTrustColor(uuid: java.util.UUID): String {
        val trust = trustManager?.getTrustScore(uuid) ?: 0
        return when {
            trust > 0 -> "§a"  // Green for positive
            trust < 0 -> "§c"  // Red for negative
            else -> "§7"       // Gray for neutral
        }
    }
    
    /**
     * Get trust level string
     */
    private fun getTrustLevel(uuid: java.util.UUID): String {
        val trust = trustManager?.getTrustScore(uuid) ?: 0
        return when {
            trust > 10 -> "Trusted"
            trust < -10 -> "Dangerous"
            else -> "Neutral"
        }
    }
    
    /**
     * Get deathban deaths count
     */
    private fun getDeathbanDeaths(uuid: java.util.UUID): String {
        val player = Bukkit.getPlayer(uuid) ?: return "0"
        return deathbanManager?.getDeathCount(player)?.toString() ?: "0"
    }
    
    /**
     * Get deathban threshold
     */
    private fun getDeathbanThreshold(): String {
        return plugin.deathbanConfig.deathtillban.toString()
    }
    
    /**
     * Get kills count
     */
    private fun getKills(uuid: java.util.UUID): String {
        return statsManager.getPlayerStats(uuid)?.kills?.toString() ?: "0"
    }
    
    /**
     * Get deaths count
     */
    private fun getDeaths(uuid: java.util.UUID): String {
        return statsManager.getPlayerStats(uuid)?.deaths?.toString() ?: "0"
    }
    
    /**
     * Get KDR ratio
     */
    private fun getKDR(uuid: java.util.UUID): String {
        val kdr = statsManager.getKDR(uuid)
        return String.format("%.2f", kdr)
    }
    
    /**
     * Get current killstreak
     */
    private fun getKillstreak(uuid: java.util.UUID): String {
        return statsManager.getPlayerStats(uuid)?.currentKillstreak?.toString() ?: "0"
    }
    
    /**
     * Get highest killstreak
     */
    private fun getHighestKillstreak(uuid: java.util.UUID): String {
        return statsManager.getPlayerStats(uuid)?.highestKillstreak?.toString() ?: "0"
    }
    
    /**
     * Get last victim
     */
    private fun getLastVictim(uuid: java.util.UUID): String {
        return statsManager.getPlayerStats(uuid)?.lastVictim ?: "None"
    }
    
    /**
     * Get formatted playtime
     */
    private fun getPlaytime(uuid: java.util.UUID): String {
        return statsManager.getFormattedPlaytime(uuid)
    }
}
