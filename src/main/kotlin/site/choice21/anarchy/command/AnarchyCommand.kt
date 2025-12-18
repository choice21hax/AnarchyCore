package site.choice21.anarchy.command

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Bukkit
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import site.choice21.anarchy.AnarchyCore

/**
 * Handles the main AnarchyCore command
 */
class AnarchyCommand : CommandExecutor {
    
    private val plugin get() = AnarchyCore.instance
    
    override fun onCommand(
        sender: CommandSender,
        command: Command,
        label: String,
        args: Array<out String>
    ): Boolean {
        // Check if plugin is fully initialized
        try {
            // Try to access statsManager - will throw if not initialized
            plugin.statsManager
        } catch (e: UninitializedPropertyAccessException) {
            sendMessage(sender, "&cPlugin is still initializing, please wait...")
            return true
        }
        
        if (args.isNullOrEmpty()) {
            sendHelp(sender)
            return true
        }
        
        when (args[0].lowercase()) {
            "reload" -> reloadConfig(sender)
            "version" -> sendVersion(sender)
            "deathban" -> handleDeathbanCommand(sender, args.getOrNull(1), args.getOrNull(2))
            else -> sendHelp(sender)
        }
        
        return true
    }
    
    private fun sendHelp(sender: CommandSender) {
        val helpMessage = """
        &6&lAnarchyCore &7- Help Menu
        &7* &a/anarchycore reload &7- Reload the plugin configuration
        &7* &a/anarchycore version &7- Show plugin version
        &7* &a/anarchycore deathban check <player> &7- Check player's death count
        &7* &a/anarchycore deathban reset <player> &7- Reset player's death count
        &7* &a/anarchycore help &7- Show this help menu
        """.trimIndent()
        
        sendMessage(sender, helpMessage)
    }
    
    private fun handleDeathbanCommand(sender: CommandSender, subCommand: String?, target: String?): Boolean {
        if (!sender.hasPermission("anarchycore.deathban.manage")) {
            sendNoPermission(sender)
            return true
        }

        // Check if deathban manager is initialized (feature might be disabled)
        try {
            plugin.deathbanManager
        } catch (e: UninitializedPropertyAccessException) {
            sendMessage(sender, "&cDeathban feature is not enabled in the configuration.")
            return true
        }

        when (subCommand?.lowercase()) {
            "check" -> {
                if (target == null) {
                    sendMessage(sender, "&cUsage: /anarchycore deathban check <player>")
                    return true
                }
                
                val player = Bukkit.getPlayer(target)
                if (player == null) {
                    sendMessage(sender, "&cPlayer not found: $target")
                    return true
                }
                
                val deaths = plugin.deathbanManager.getDeathCount(player)
                sendMessage(sender, "&a$target has $deaths death(s) before ban.")
            }
            
            "reset" -> {
                if (target == null) {
                    sendMessage(sender, "&cUsage: /anarchycore deathban reset <player>")
                    return true
                }
                
                val player = Bukkit.getPlayer(target)
                if (player == null) {
                    sendMessage(sender, "&cPlayer not found: $target")
                    return true
                }
                
                plugin.deathbanManager.resetDeathCount(player)
                sendMessage(sender, "&aReset death count for $target")
                
                if (player.isOnline) {
                    sendMessage(player, "&aYour death count has been reset by ${sender.name}")
                }
            }
            
            else -> {
                sendMessage(sender, """
                    &6&lDeathban Commands:
                    &7* &a/anarchycore deathban check <player> &7- Check player's death count
                    &7* &a/anarchycore deathban reset <player> &7- Reset player's death count
                """.trimIndent())
            }
        }
        
        return true
    }
    
    private fun reloadConfig(sender: CommandSender) {
        if (!sender.hasPermission("anarchycore.admin")) {
            sendNoPermission(sender)
            return
        }
        
        try {
            plugin.reloadConfig()
            sendMessage(sender, "&aConfiguration reloaded!")
        } catch (e: Exception) {
            sendMessage(sender, "&cFailed to reload config: ${e.message}")
            plugin.logger.severe("Failed to reload config: ${e.message}")
            e.printStackTrace()
        }
    }
    
    private fun sendVersion(sender: CommandSender) {
        val version = plugin.description.version
        val authors = plugin.description.authors.joinToString(", ")
        
        val message = """
            &6&lAnarchyCore &7v$version
            &7Authors: &f$authors
            &7Website: &f${plugin.description.website}
            &7API Version: &f${plugin.description.apiVersion}
        """.trimIndent()
        
        sendMessage(sender, message)
    }
    
    private fun sendMessage(recipient: CommandSender, message: String) {
        val formattedMessage = message.replace("&", "§")
        
        if (recipient is Player) {
            recipient.sendMessage(Component.text(formattedMessage))
        } else {
            // Strip color codes for console
            recipient.sendMessage(formattedMessage.replace("§[0-9a-fk-or]".toRegex(), ""))
        }
    }
    
    private fun sendNoPermission(sender: CommandSender) {
        sendMessage(sender, "&cYou don't have permission to use this command!")
    }
}
