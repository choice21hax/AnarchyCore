package site.choice21.anarchy.config

import org.bukkit.configuration.ConfigurationSection

/**
 * Configuration for the Farlands feature
 */
data class FarlandsConfig(
    val enabled: Boolean,
    val buildable: Boolean,
    val bugged: Boolean
) {
    companion object {
        fun fromConfig(config: org.bukkit.configuration.Configuration): FarlandsConfig {
            val featuresSection = config.getConfigurationSection("features")
            val enabled = featuresSection?.getBoolean("farlands", true) ?: true
            
            val farlandsSection = config.getConfigurationSection("farlands")
            val buildable = farlandsSection?.getBoolean("buildable", true) ?: true
            val bugged = farlandsSection?.getBoolean("bugged", false) ?: false
            
            return FarlandsConfig(enabled, buildable, bugged)
        }
    }
}
