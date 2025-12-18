package site.choice21.anarchy.config

import org.bukkit.Material
import org.bukkit.configuration.ConfigurationSection

/**
 * Configuration data class for bloodstains feature
 * 
 * @property enabled Whether bloodstains are enabled
 * @property material The material used for bloodstains
 * @property cleanable Whether bloodstains can be cleaned by right-clicking
 */
data class BloodstainConfig(
    val enabled: Boolean,
    val material: Material,
    val cleanable: Boolean
) {
    companion object {
        fun fromConfig(config: ConfigurationSection): BloodstainConfig {
            val bloodstainSection = config.getConfigurationSection("bloodstains") ?: 
                throw IllegalStateException("'bloodstains' section not found in config")
            
            val materialName = bloodstainSection.getString("material", "minecraft:redstone")!!
            val material = try {
                Material.valueOf(materialName.uppercase().replace("minecraft:", ""))
            } catch (e: IllegalArgumentException) {
                Material.REDSTONE
            }
            
            return BloodstainConfig(
                enabled = config.getBoolean("features.bloodstains", false),
                material = material,
                cleanable = bloodstainSection.getBoolean("cleanable", true)
            )
        }
    }
}
