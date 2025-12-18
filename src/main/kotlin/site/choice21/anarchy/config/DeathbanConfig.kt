package site.choice21.anarchy.config

import org.bukkit.configuration.ConfigurationSection

data class DeathbanConfig(
    val enabled: Boolean,
    val deathtillban: Int,
    val deathtime: Int,
    val deathcmd: String,
    val revivecmd: String,
    val deathbanops: Boolean
) {
    companion object {
        fun fromConfig(config: ConfigurationSection): DeathbanConfig {
            val deathbanSection = config.getConfigurationSection("deathban") ?: 
                throw IllegalStateException("'deathban' section not found in config")
            
            return DeathbanConfig(
                enabled = config.getBoolean("features.deathban", true),
                deathtillban = deathbanSection.getInt("deathtillban", 1),
                deathtime = deathbanSection.getInt("deathtime", 480),
                deathcmd = deathbanSection.getString("deathcmd", "ban {duration} You have been banned since you have been killed")!!,
                revivecmd = deathbanSection.getString("revivecmd", "unban You have been unbanned since you have been revived")!!,
                deathbanops = deathbanSection.getBoolean("deathbanops", true)
            )
        }
    }
}
