package site.choice21.anarchy.config

import org.bukkit.configuration.ConfigurationSection

/**
 * Configuration data class for trust system
 * 
 * @property enabled Whether trust system is enabled
 * @property bounties Whether bounties are enabled
 * @property startingTrust The starting trust score for new players
 */
data class TrustConfig(
    val enabled: Boolean,
    val bounties: Boolean,
    val startingTrust: Int
) {
    companion object {
        fun fromConfig(config: ConfigurationSection): TrustConfig {
            val trustSection = config.getConfigurationSection("trust") ?: 
                throw IllegalStateException("'trust' section not found in config")
            
            return TrustConfig(
                enabled = config.getBoolean("features.trust", true),
                bounties = trustSection.getBoolean("bounties", true),
                startingTrust = trustSection.getInt("startingtrust", 0)
            )
        }
    }
}
