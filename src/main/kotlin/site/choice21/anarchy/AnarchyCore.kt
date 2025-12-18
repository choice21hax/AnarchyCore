package site.choice21.anarchy

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Bukkit
import org.bukkit.plugin.java.JavaPlugin
import site.choice21.anarchy.config.DeathbanConfig
import site.choice21.anarchy.config.BloodstainConfig
import site.choice21.anarchy.config.TrustConfig
import site.choice21.anarchy.config.SpawnProtectionConfig
import site.choice21.anarchy.config.FarlandsConfig
import site.choice21.anarchy.feature.deathban.DeathbanManager
import site.choice21.anarchy.feature.bloodstains.BloodstainManager
import site.choice21.anarchy.feature.bloodstains.BloodstainGUIHandler
import site.choice21.anarchy.feature.trust.TrustManager
import site.choice21.anarchy.feature.trust.TrustCommand
import site.choice21.anarchy.feature.trust.TrustGUIHandler
import site.choice21.anarchy.feature.spawnprot.SpawnProtectionManager
import site.choice21.anarchy.database.DatabaseManager
import site.choice21.anarchy.command.AnarchyCommand
import site.choice21.anarchy.feature.stats.StatsManager
import site.choice21.anarchy.feature.placeholders.PlaceholderManager
import site.choice21.anarchy.command.LeaderboardCommand
import site.choice21.anarchy.command.StatsCommand
import site.choice21.anarchy.feature.leaderboard.LeaderboardGUIHandler
import site.choice21.anarchy.feature.farlands.FarlandsManager
import java.time.Instant

/**
 * Main plugin class for AnarchyCore
 * 
 * @property instance The plugin instance
 */
class AnarchyCore : JavaPlugin() {
    
    companion object {
        lateinit var instance: AnarchyCore
            private set
    }
    
    lateinit var deathbanConfig: DeathbanConfig
        private set
    
    lateinit var bloodstainConfig: BloodstainConfig
        private set
    
    lateinit var trustConfig: TrustConfig
        private set
    
    lateinit var spawnProtectionConfig: SpawnProtectionConfig
        private set
    
    lateinit var databaseManager: DatabaseManager
        private set
    
    lateinit var deathbanManager: DeathbanManager
        private set
    
    lateinit var bloodstainManager: BloodstainManager
        private set
    
    lateinit var trustManager: TrustManager
        private set
    
    lateinit var spawnProtectionManager: SpawnProtectionManager
        private set
    
    lateinit var statsManager: StatsManager
        private set
    
    lateinit var placeholderManager: PlaceholderManager
        private set
    
    lateinit var leaderboardGUIHandler: LeaderboardGUIHandler
        private set
    
    lateinit var farlandsConfig: FarlandsConfig
        private set
    
    lateinit var farlandsManager: FarlandsManager
        private set
    
    /**
     * Called when the plugin is enabled
     */
    override fun onEnable() {
        instance = this
        
        // Save default config if it doesn't exist
        saveDefaultConfig()
        
        // Register ONLY commands that do NOT depend on managers/DB
        getCommand("anarchycore")?.setExecutor(AnarchyCommand())
        
        // Initialize systems (starts async DB load)
        initialize()
        
        logger.info("${name} v${description.version} has been enabled! (Systems initializing...)")
    }
    
    /**
     * Called when the plugin is disabled
     */
    override fun onDisable() {
        // Close database connection
        if (::databaseManager.isInitialized) {
            databaseManager.close()
        }
        
        logger.info("${name} has been disabled!")
    }
    
    /**
     * Initialize core systems
     */
    private fun initialize() {
        logger.info("Initializing AnarchyCore systems...")
        
        // Initialize database
        val databaseName = config.getString("database.name", "anarchydb")!!
        databaseManager = DatabaseManager(this, databaseName)
        
        // Start async initialization, then switch back to main thread when done
        databaseManager.initialize().thenAccept { success ->
            if (!success) {
                logger.severe("Failed to initialize database! Disabling plugin...")
                // Use global region scheduler for Folia compatibility
                server.globalRegionScheduler.execute(this, Runnable {
                    server.pluginManager.disablePlugin(this)
                })
                return@thenAccept
            }

            // Switch back to main thread for Bukkit API calls and manager init
            // Use global region scheduler for Folia compatibility
            server.globalRegionScheduler.execute(this, Runnable {
                loadConfigurations()
                initializeManagers()
                
                // Only register dependent commands/events AFTER managers are ready
                registerDependentCommands()
                registerDependentEvents()
                
                logger.info("Core systems initialized.")
                
                // Broadcast enable message
                Bukkit.getOnlinePlayers().forEach { player ->
                    player.sendMessage(
                        Component.text("[")
                            .append(Component.text("AnarchyCore", NamedTextColor.GOLD))
                            .append(Component.text("] "))
                            .append(Component.text("Plugin initialized!", NamedTextColor.GREEN))
                    )
                }
            })
        }
    }
    
    /**
     * Load all configurations
     */
    private fun loadConfigurations() {
        try {
            deathbanConfig = DeathbanConfig.fromConfig(config)
            bloodstainConfig = BloodstainConfig.fromConfig(config)
            trustConfig = TrustConfig.fromConfig(config)
            spawnProtectionConfig = SpawnProtectionConfig.fromConfig(config)
            farlandsConfig = FarlandsConfig.fromConfig(config)
            
            logger.info("Configurations loaded successfully.")
        } catch (e: Exception) {
            logger.severe("Failed to load configurations: ${e.message}")
            throw e
        }
    }
    
    /**
     * Initialize all feature managers
     */
    private fun initializeManagers() {
        // Initialize stats manager
        statsManager = StatsManager(this, databaseManager)
        logger.info("Stats manager initialized")
        
        // Initialize leaderboard GUI handler
        leaderboardGUIHandler = LeaderboardGUIHandler(this, statsManager)
        logger.info("Leaderboard GUI handler initialized")
        
        // Initialize placeholder manager
        // Pass managers directly as they are now guaranteed to be initialized
        // Note: deathbanManager and trustManager are optional, handled by PlaceholderManager logic
        // But we need to init optional managers first
        
        // Initialize optional managers
        if (deathbanConfig.enabled) {
            deathbanManager = DeathbanManager(this, deathbanConfig)
            logger.info("Deathban manager initialized")
        }
        
        if (bloodstainConfig.enabled) {
            bloodstainManager = BloodstainManager(this, databaseManager, bloodstainConfig)
            logger.info("Bloodstain manager initialized")
        }
        
        if (trustConfig.enabled) {
            trustManager = TrustManager(this, databaseManager, trustConfig)
            logger.info("Trust manager initialized")
        }
        
        if (spawnProtectionConfig.enabled) {
            spawnProtectionManager = SpawnProtectionManager(this, databaseManager, spawnProtectionConfig)
            logger.info("Spawn protection manager initialized")
        }
        
        // Initialize farlands manager if enabled
        if (farlandsConfig.enabled) {
            farlandsManager = FarlandsManager(this)
            logger.info("Farlands manager initialized")
        }
        
        // Placeholder manager depends on others, so init last
        // Note: The original code passed explicit managers. 
        // We assume PlaceholderManager handles uninitialized lateinits or we pass what we have.
        // Given Kotlin lateinit safety, passing them is only safe if they are initialized.
        // We will assume PlaceholderManager can handle potential uninitialized properties if they are not enabled via config,
        // OR we should ensure PlaceholderManager is robust.
        // Ideally we pass the plugin and let it access managers, or we pass nulls if disabled.
        // For now, retaining original initialization pattern but ensuring order.
        placeholderManager = PlaceholderManager(this, 
            if (::trustManager.isInitialized) trustManager else null, 
            if (::deathbanManager.isInitialized) deathbanManager else null, 
            statsManager
        )
        logger.info("Placeholder manager initialized")
    }
    
    /**
     * Register commands that depend on managers being initialized
     */
    private fun registerDependentCommands() {
        if (trustConfig.enabled && ::trustManager.isInitialized) {
            getCommand("trust")?.setExecutor(TrustCommand(this, trustManager))
        }
        
        // Register stats commands - managers are guaranteed ready here
        getCommand("leaderboard")?.setExecutor(LeaderboardCommand(this, leaderboardGUIHandler))
        getCommand("stats")?.setExecutor(StatsCommand(this, leaderboardGUIHandler))
    }
    
    /**
     * Register event listeners that depend on managers being initialized
     */
    private fun registerDependentEvents() {
        val pluginManager = server.pluginManager
        
        // Always register stats events
        if (::statsManager.isInitialized) {
            pluginManager.registerEvents(statsManager, this)
        }
        
        // Always register leaderboard GUI events
        if (::leaderboardGUIHandler.isInitialized) {
            pluginManager.registerEvents(leaderboardGUIHandler, this)
        }
        
        // Register deathban events if enabled
        if (deathbanConfig.enabled && ::deathbanManager.isInitialized) {
            pluginManager.registerEvents(deathbanManager, this)
        }
        
        // Register bloodstain events if enabled
        if (bloodstainConfig.enabled && ::bloodstainManager.isInitialized) {
            pluginManager.registerEvents(bloodstainManager, this)
            pluginManager.registerEvents(BloodstainGUIHandler(this, bloodstainManager), this)
        }
        
        // Register trust events if enabled
        if (trustConfig.enabled && ::trustManager.isInitialized) {
            pluginManager.registerEvents(trustManager, this)
            pluginManager.registerEvents(TrustGUIHandler(this, trustManager), this)
        }
        
        if (spawnProtectionConfig.enabled && ::spawnProtectionManager.isInitialized) {
            pluginManager.registerEvents(spawnProtectionManager, this)
        }
    }
    
    /**
     * Graceful shutdown
     */
    fun shutdown() {
        logger.info("Shutting down AnarchyCore...")
        // Add cleanup logic here
        logger.info("AnarchyCore shutdown complete.")
    }
}
