package site.choice21.anarchy.feature.trust

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin

/**
 * Command executor for /trust command
 * 
 * @property plugin The plugin instance
 * @property trustManager The trust manager
 */
class TrustCommand(
    private val plugin: JavaPlugin,
    private val trustManager: TrustManager
) : CommandExecutor {
    
    override fun onCommand(
        sender: CommandSender,
        command: Command,
        label: String,
        args: Array<out String>
    ): Boolean {
        if (sender !is Player) {
            sender.sendMessage("This command can only be used by players.")
            return true
        }
        
        if (args.isEmpty()) {
            sender.sendMessage(
                Component.text("Usage: /trust <player>")
                    .color(NamedTextColor.RED)
            )
            return true
        }
        
        val targetName = args[0]
        trustManager.openTrustGUI(sender, targetName)
        
        return true
    }
}
