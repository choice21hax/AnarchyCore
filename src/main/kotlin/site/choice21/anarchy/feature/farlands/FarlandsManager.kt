package site.choice21.anarchy.feature.farlands

import java.util.Random
import org.bukkit.Bukkit
import org.bukkit.ChatColor
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.World
import org.bukkit.WorldCreator
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.generator.ChunkGenerator
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.util.noise.PerlinNoiseGenerator
import org.bukkit.util.noise.SimplexNoiseGenerator

class FarlandsManager(private val plugin: JavaPlugin) : CommandExecutor {
    
    init {
        registerCommand()
        // Defer world creation to avoid Folia initialization issues
        // Use global region scheduler for Folia compatibility
        plugin.server.globalRegionScheduler.execute(plugin, Runnable {
            try {
                createFarlandsWorld()
            } catch (e: UnsupportedOperationException) {
                plugin.logger.warning("Farlands world creation not supported on this server type (Folia). Feature disabled.")
            }
        })
    }
    
    private fun createFarlandsWorld() {
        val creator = WorldCreator("farlands")
        creator.generator(FarLandsChunkGenerator())
        creator.generateStructures(true)
        val world = creator.createWorld()
        plugin.logger.info("Farlands world created successfully!")
    }
    
    private fun registerCommand() {
        val command = plugin.getCommand("farlands")
        command?.setExecutor(this)
    }
    
    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<String>): Boolean {
        if (sender is Player) {
            val world = Bukkit.getWorld("farlands")
            if (world == null) {
                sender.sendMessage("${ChatColor.RED}Farlands world is not available on this server type.")
                return true
            }
            
            val worldBorder = world.worldBorder
            val borderSize = worldBorder.size
            val safeSpot = Location(world, borderSize / 2, 100.0, 0.0)
            
            sender.teleport(safeSpot)
            sender.sendMessage("${ChatColor.GREEN}Welcome to the Far Lands. Generation starts at world border!")
        }
        return true
    }
    
    class FarLandsChunkGenerator : ChunkGenerator() {
        
        override fun shouldGenerateStructures(): Boolean = true
        
        override fun generateChunkData(
            world: World, 
            random: Random, 
            chunkX: Int, 
            chunkZ: Int, 
            biome: BiomeGrid
        ): ChunkData {
            val chunk = createChunkData(world)
            val blockX = chunkX shl 4
            val blockZ = chunkZ shl 4
            
            // Get world border to determine farlands start
            val worldBorder = world.worldBorder
            val borderSize = worldBorder.size
            val borderCenterX = worldBorder.center.x
            val borderCenterZ = worldBorder.center.z
            
            // Calculate distance from world border center
            val distanceFromCenter = Math.sqrt(
                Math.pow((blockX - borderCenterX).toDouble(), 2.0) + 
                Math.pow((blockZ - borderCenterZ).toDouble(), 2.0)
            )
            
            // Farlands start at world border edge
            val isFarlands = distanceFromCenter >= borderSize / 2
            
            val terrainNoise = PerlinNoiseGenerator(random)
            val caveNoise = SimplexNoiseGenerator(random)
            val islandNoise = PerlinNoiseGenerator(Random(random.nextLong()))
            
            for (x in 0..15) {
                for (z in 0..15) {
                    val worldX = blockX + x
                    val worldZ = blockZ + z
                    
                    val height = if (isFarlands) {
                        // Enhanced farlands terrain - more extreme the further from border
                        val distanceBeyondBorder = distanceFromCenter - (borderSize / 2)
                        val intensityFactor = 1.0 + (distanceBeyondBorder / 1000.0) // Increases intensity with distance
                        
                        val scale = 1.0E-7 / intensityFactor // Smaller scale = more dramatic terrain
                        val noiseX = terrainNoise.noise(worldX * scale, 0.0)
                        val noiseZ = terrainNoise.noise(0.0, worldZ * scale)
                        val additionalNoise = terrainNoise.noise(worldX * 0.002, worldZ * 0.002) * intensityFactor
                        
                        64 + ((noiseX + noiseZ + additionalNoise) * 256.0 * intensityFactor).toInt()
                    } else {
                        // Normal terrain inside world border
                        val noise = terrainNoise.noise(worldX * 0.01, worldZ * 0.01)
                        64 + (noise * 16.0).toInt()
                    }
                    
                    // Generate terrain columns
                    for (y in 0..height) {
                        val caveVal = caveNoise.noise(worldX * 0.05, y * 0.05, worldZ * 0.05)
                        if (caveVal > 0.3) {
                            var block = if (y == height) Material.GRASS_BLOCK else Material.STONE
                            
                            // Ore generation with higher rates in farlands
                            val oreMultiplier = if (isFarlands) 2 else 1
                            
                            if (y < 128 && random.nextInt(20 / oreMultiplier) == 0)
                                block = Material.COAL_ORE
                            if (y < 64 && random.nextInt(30 / oreMultiplier) == 0)
                                block = Material.IRON_ORE
                            if (y < 32 && random.nextInt(50 / oreMultiplier) == 0)
                                block = Material.GOLD_ORE
                            if (y < 16 && random.nextInt(40 / oreMultiplier) == 0)
                                block = Material.REDSTONE_ORE
                            if (y < 16 && random.nextInt(80 / oreMultiplier) == 0)
                                block = Material.DIAMOND_ORE
                            if (y < 32 && random.nextInt(100 / oreMultiplier) == 0)
                                block = Material.EMERALD_ORE
                            
                            // Add lava at low levels in farlands for extra danger
                            if (isFarlands && y < 10 && random.nextInt(50) == 0)
                                block = Material.LAVA
                            
                            chunk.setBlock(x, y, z, block)
                        }
                    }
                    
                    // Floating islands in farlands (more common)
                    if (isFarlands) {
                        for (y in 100..150) {
                            val islandVal = islandNoise.noise(worldX * 0.02, y * 0.02, worldZ * 0.02)
                            if (islandVal > 0.4) { // Lower threshold = more islands
                                chunk.setBlock(x, y, z, Material.DIRT)
                                if (y + 1 <= 255) {
                                    chunk.setBlock(x, y + 1, z, Material.GRASS_BLOCK)
                                }
                            }
                        }
                    } else {
                        // Normal floating islands
                        for (y in 100..150) {
                            val islandVal = islandNoise.noise(worldX * 0.02, y * 0.02, worldZ * 0.02)
                            if (islandVal > 0.6) {
                                chunk.setBlock(x, y, z, Material.DIRT)
                                if (y + 1 <= 255) {
                                    chunk.setBlock(x, y + 1, z, Material.GRASS_BLOCK)
                                }
                            }
                        }
                    }
                }
            }
            
            return chunk
        }
    }
}
