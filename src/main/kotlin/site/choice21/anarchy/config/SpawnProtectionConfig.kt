package site.choice21.anarchy.config

import org.bukkit.configuration.ConfigurationSection
import java.time.Duration
import java.time.temporal.ChronoUnit

/**
 * Configuration data class for spawn protection feature
 * 
 * @property enabled Whether spawn protection is enabled
 * @property protectionTime The duration of spawn protection
 */
data class SpawnProtectionConfig(
    val enabled: Boolean,
    val protectionTime: Duration
) {
    companion object {
        fun fromConfig(config: ConfigurationSection): SpawnProtectionConfig {
            val spawnprotSection = config.getConfigurationSection("spawnprot") ?: 
                throw IllegalStateException("'spawnprot' section not found in config")
            
            val timeString = spawnprotSection.getString("time", "15s")!!
            val protectionTime = try {
                parseDuration(timeString)
            } catch (e: Exception) {
                Duration.ofSeconds(15)
            }
            
            return SpawnProtectionConfig(
                enabled = config.getBoolean("features.spawnprot", true),
                protectionTime = protectionTime
            )
        }
        
        /**
         * Parse duration string like "15s", "1m", "2h", etc.
         */
        private fun parseDuration(durationString: String): Duration {
            val regex = Regex("(\\d+)([smhd])")
            val match = regex.matchEntire(durationString.lowercase())
                ?: throw IllegalArgumentException("Invalid duration format: $durationString")
            
            val value = match.groupValues[1].toLong()
            val unit = when (match.groupValues[2]) {
                "s" -> ChronoUnit.SECONDS
                "m" -> ChronoUnit.MINUTES
                "h" -> ChronoUnit.HOURS
                "d" -> ChronoUnit.DAYS
                else -> throw IllegalArgumentException("Unknown time unit: ${match.groupValues[2]}")
            }
            
            return Duration.of(value, unit)
        }
    }
}
