package site.choice21.anarchy.command

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter
import org.bukkit.entity.Player
import site.choice21.anarchy.AnarchyCore

import site.choice21.anarchy.feature.leaderboard.LeaderboardGUIHandler

/**
 * Command executor for the leaderboard command
 */
class LeaderboardCommand(
    private val plugin: AnarchyCore,
    private val guiHandler: LeaderboardGUIHandler
) : CommandExecutor, TabCompleter {
    
    override fun onCommand(
        sender: CommandSender,
        command: Command,
        label: String,
        args: Array<out String>
    ): Boolean {
        if (sender !is Player) {
            sender.sendMessage(
                Component.text("This command can only be used by players.", NamedTextColor.RED)
            )
            return true
        }
        
        // Always open GUI for players
        guiHandler.openLeaderboardMenu(sender)
        return true
    }
    
    override fun onTabComplete(
        sender: CommandSender,
        command: Command,
        alias: String,
        args: Array<out String>
    ): List<String> {
        return emptyList() // No tab completion needed for GUI-only command
    }
}
