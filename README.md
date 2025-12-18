# AnarchyCore

A Minecraft plugin for Folia 1.21.8 created by choice21.

## Description

AnarchyCore is a powerful Minecraft plugin designed for anarchy servers running on Folia 1.21.8. This plugin provides essential functionality for managing and maintaining anarchy gameplay environments with advanced features like bloodstains, trust systems, spawn protection, and deathban management.

## Features

### Core Features
- **SQLite Database Integration**: Persistent data storage for all plugin features
- **Folia-compatible multithreading support**: Optimized for modern Minecraft servers
- **Modern Kotlin implementation**: Clean, efficient, and maintainable code
- **Extensible plugin architecture**: Easy to add new features
- **Comprehensive configuration system**: Fine-tune every aspect of the plugin

### Bloodstains System
- **Visual Death Markers**: When a player is killed, a bloodstain appears at the death location
- **Interactive GUI**: Right-click bloodstains to view detailed information about the death
- **Victim Information**: Shows the victim's name, UUID, and inventory at time of death
- **Killer Information**: Displays the killer's name (hidden with random characters if invisibility effect is active)
- **Inventory Preview**: View what the victim had in their inventory when they died
- **Cleanable Bloodstains**: Players can clean bloodstains to remove them from the world
- **Configurable Material**: Choose which block type represents bloodstains
- **Persistent Storage**: Bloodstains survive server restarts

### Trust System
- **Player Trust Scores**: Each player has a trust score that indicates their reputation
- **Dynamic Trust Management**: Increase or decrease player trust scores with reasons
- **GUI-Based Management**: Intuitive graphical interface for managing trust
- **Trust History**: Complete audit trail of all trust changes with timestamps and reasons
- **Placeholder Support**: Use `%trust%` placeholder in other plugins
- **Color-Coded Trust Levels**: Visual indicators for trustworthiness (Green = trustworthy, Red = dangerous)
- **Starting Trust Configuration**: Set default trust scores for new players
- **Command Integration**: `/trust <player>` command for easy access

### Spawn Protection
- **Temporary Invincibility**: New players receive protection from damage for a configurable time
- **Configurable Duration**: Set protection time using formats like "15s", "1m", "2h"
- **Mob Targeting Prevention**: Mobs will not target protected players
- **Visual Notifications**: Players are informed when protection starts and ends
- **Persistent Across Restarts**: Protection status survives server restarts
- **Automatic Expiration**: Protection automatically expires after the configured time
- **Database Storage**: Protection records stored in SQLite database

### Deathban System
- **Configurable Death Limits**: Set number of deaths before ban
- **Time-Based Bans**: Automatic temporary bans after death threshold
- **Custom Commands**: Configurable ban and unban commands
- **Operator Exemptions**: Option to exclude operators from deathban
- **Revival System**: Support for reviving banned players

## Requirements

- Minecraft Server: Folia 1.21.8
- Java: 17 or higher
- Maven: 3.6 or higher

## Installation

1. Clone this repository
2. Build the plugin using `mvn clean package`
3. Copy the resulting JAR file to your server's `plugins` directory
4. Restart your server
5. Configure the plugin in `plugins/AnarchyCore/config.yml`

## Building

```bash
mvn clean package
```

## Configuration

The plugin generates a comprehensive configuration file at `plugins/AnarchyCore/config.yml` on first startup. Key configuration sections include:

### Database Configuration
```yaml
database:
  type: sqlite
  name: anarchydb  # Database filename (will have .sqlite extension)
```

### Feature Toggles
```yaml
features:
  deathban: true      # Enable/disable deathban system
  bloodstains: false  # Enable/disable bloodstains
  trust: true         # Enable/disable trust system
  invisibility: true  # Enable invisibility name hiding
  spawnprot: true     # Enable/disable spawn protection
```

### Bloodstains Configuration
```yaml
bloodstains:
  material: "minecraft:redstone"  # Block type for bloodstains
  cleanable: true                 # Allow players to clean bloodstains
```

### Trust System Configuration
```yaml
trust:
  bounties: true      # Enable bounty system (placeholder for future feature)
  startingtrust: 0   # Default trust score for new players
```

### Spawn Protection Configuration
```yaml
spawnprot:
  time: 15s  # Protection duration (supports s, m, h, d suffixes)
```

### Deathban Configuration
```yaml
deathban:
  deathtillban: 1                                    # Deaths before ban
  deathtime: 480                                      # Ban duration in minutes
  deathcmd: "ban {duration} You have been banned since you have been killed"
  revivecmd: "unban You have been unbanned since you have been revived"
  deathbanops: true                                   # Ban operators too
```

## Placeholders

The plugin supports the following placeholders for use with other plugins (like PlaceholderAPI):

### Trust System Placeholders
- `%trust%` - Player's trust score (numeric value)
- `%trust_color%` - Color code based on trust level (§a for positive, §c for negative, §7 for neutral)
- `%trust_level%` - String representation ("Trusted", "Neutral", "Dangerous")

### Deathban Placeholders
- `%deathban_deaths%` - How many deaths the player has accumulated toward the threshold
- `%deathban_threshold%` - The configured death limit

### Statistics Placeholders
- `%kills%` - Total kills
- `%deaths%` - Total deaths
- `%kdr%` - Kills/Deaths ratio (if deaths = 0 → return kills)
- `%killstreak%` - Current streak since last death
- `%highest_killstreak%` - Best streak historically
- `%last_victim%` - Last player this player killed
- `%playtime%` - Total playtime formatted (e.g., "2h 30m")

## Commands

### `/anarchycore`
Main command for AnarchyCore administration.

**Permission:** `anarchycore.admin`

**Usage:** `/anarchycore [subcommand]`

**Subcommands:**
- `reload` - Reload plugin configuration
- `version` - Show plugin version information
- `deathban check <player>` - Check player's death count
- `deathban reset <player>` - Reset player's death count

### `/trust`
Manage player trust levels.

**Permission:** `anarchycore.trust.manage`

**Usage:** `/trust <player>`

Opens a GUI where you can:
- Increase/decrease trust by 10 points
- View trust history
- See current trust level with color coding

### `/leaderboard`
View player statistics through a fully GUI-based interface.

**Aliases:** `lb`, `stats`

**Usage:** `/leaderboard`

Opens an interactive GUI with two main options:

**Main Menu Options:**
- **Your Statistics** - View your personal stats including kills, deaths, KDR, killstreaks, and playtime
- **Top Players** - View leaderboards showing the best players in all categories

**GUI Features:**
- **Personal Stats Display**: Shows your complete statistics with visual indicators
- **Top Players Leaderboards**: Displays top 5 players in each category:
  - Kills (Diamond Sword)
  - K/D Ratio (Golden Apple) 
  - Killstreaks (Blaze Powder)
  - Playtime (Clock)
- **Interactive Navigation**: Click buttons to navigate between menus
- **Visual Feedback**: Color-coded items and descriptions for easy understanding

**Example Usage:**
- `/leaderboard` - Opens the main leaderboard menu
- Click "Your Statistics" to view personal stats
- Click "Top Players" to view all leaderboards
- Use the back button to return to previous menus

## Permissions

- `anarchycore.*` - Access to all AnarchyCore commands (default: op)
- `anarchycore.admin` - Access to admin commands (default: op)
- `anarchycore.deathban.bypass` - Bypass deathban system (default: op)
- `anarchycore.deathban.manage` - Manage deathban system (default: op)
- `anarchycore.trust.manage` - Manage trust system (default: true)
- `anarchycore.bloodstains.clean` - Clean bloodstains (default: true)

## Database Schema

The plugin creates several SQLite tables to store data:

### Bloodstains Table
- Stores information about player deaths and bloodstain locations
- Includes victim/killer information, inventory data, and timestamps

### Trust Table
- Stores player trust scores and metadata
- Tracks current trust levels for all players

### Trust History Table
- Complete audit trail of trust changes
- Records who changed trust, when, and why

### Spawn Protection Table
- Tracks active spawn protection for players
- Stores protection end times and status

## GUI Systems

### Bloodstain GUI
- **Victim Information Panel**: Shows victim details and UUID
- **Killer Information Panel**: Displays killer (name hidden if invisibility effect active)
- **Time Information**: Shows when the death occurred
- **Inventory Preview**: Displays victim's inventory at death
- **Clean Button**: Option to remove the bloodstain

### Trust Management GUI
- **Current Trust Display**: Shows player's current trust score with color coding
- **Increase Trust Button**: Add +10 to trust score (requires reason)
- **Decrease Trust Button**: Remove -10 from trust score (requires reason)
- **Reason Input**: Players provide reasons for trust changes via chat

## API Integration

The plugin supports placeholders for integration with other plugins:
- `%trust% - Displays a player's current trust score

## Support

For support and issues, please contact choice21 or visit https://choice21.site

## License

This project is licensed under the MIT License.
