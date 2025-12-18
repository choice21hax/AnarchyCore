package site.choice21.anarchy.database

import org.bukkit.plugin.java.JavaPlugin
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException
import java.util.concurrent.CompletableFuture
import java.util.logging.Logger

/**
 * Database manager for SQLite operations
 * 
 * @property plugin The plugin instance
 * @property databaseName The name of the database file
 */
class DatabaseManager(
    private val plugin: JavaPlugin,
    private val databaseName: String
) {
    private val logger: Logger = plugin.logger
    private var connection: Connection? = null
    
    /**
     * Initialize the database connection and create tables
     */
    fun initialize(): CompletableFuture<Boolean> {
        return CompletableFuture.supplyAsync {
            try {
                // Load SQLite JDBC driver
                Class.forName("org.sqlite.JDBC")
                
                // Create database file path
                val databasePath = plugin.dataFolder.absolutePath
                val databaseFile = "$databasePath/$databaseName.sqlite"
                
                // Connect to database
                connection = DriverManager.getConnection("jdbc:sqlite:$databaseFile")
                logger.info("Database connection established: $databaseFile")
                
                // Create tables
                createTables()
                
                true
            } catch (e: Exception) {
                logger.severe("Failed to initialize database: ${e.message}")
                e.printStackTrace()
                false
            }
        }
    }
    
    /**
     * Close the database connection
     */
    fun close() {
        try {
            connection?.close()
            logger.info("Database connection closed")
        } catch (e: SQLException) {
            logger.severe("Error closing database connection: ${e.message}")
        }
    }
    
    /**
     * Get the database connection
     * 
     * @return The database connection
     * @throws SQLException If connection is not established
     */
    fun getConnection(): Connection {
        return connection ?: throw SQLException("Database connection not established")
    }
    
    /**
     * Execute a database update operation
     * 
     * @param sql The SQL statement to execute
     * @param parameters The parameters for the prepared statement
     * @return CompletableFuture containing the number of affected rows
     */
    fun executeUpdate(sql: String, vararg parameters: Any): CompletableFuture<Int> {
        return CompletableFuture.supplyAsync {
            try {
                val conn = getConnection()
                conn.prepareStatement(sql).use { stmt ->
                    parameters.forEachIndexed { index, param ->
                        stmt.setObject(index + 1, param)
                    }
                    stmt.executeUpdate()
                }
            } catch (e: SQLException) {
                logger.severe("Error executing update: ${e.message}")
                throw e
            }
        }
    }
    
    /**
     * Execute a database query operation
     * 
     * @param sql The SQL query to execute
     * @param parameters The parameters for the prepared statement
     * @param mapper Function to map ResultSet to desired type
     * @return CompletableFuture containing the query results
     */
    fun <T> executeQuery(
        sql: String, 
        parameters: Array<Any> = emptyArray(),
        mapper: (java.sql.ResultSet) -> T
    ): CompletableFuture<List<T>> {
        return CompletableFuture.supplyAsync {
            try {
                val conn = getConnection()
                conn.prepareStatement(sql).use { stmt ->
                    parameters.forEachIndexed { index, param ->
                        stmt.setObject(index + 1, param)
                    }
                    stmt.executeQuery().use { rs ->
                        val results = mutableListOf<T>()
                        while (rs.next()) {
                            results.add(mapper(rs))
                        }
                        results
                    }
                }
            } catch (e: SQLException) {
                logger.severe("Error executing query: ${e.message}")
                throw e
            }
        }
    }
    
    /**
     * Execute a database query that returns a single result
     * 
     * @param sql The SQL query to execute
     * @param parameters The parameters for the prepared statement
     * @param mapper Function to map ResultSet to desired type
     * @return CompletableFuture containing the single result or null
     */
    fun <T> executeQuerySingle(
        sql: String, 
        parameters: Array<Any> = emptyArray(),
        mapper: (java.sql.ResultSet) -> T
    ): CompletableFuture<T?> {
        return CompletableFuture.supplyAsync {
            try {
                val conn = getConnection()
                conn.prepareStatement(sql).use { stmt ->
                    parameters.forEachIndexed { index, param ->
                        stmt.setObject(index + 1, param)
                    }
                    stmt.executeQuery().use { rs ->
                        if (rs.next()) {
                            mapper(rs)
                        } else {
                            null
                        }
                    }
                }
            } catch (e: SQLException) {
                logger.severe("Error executing single query: ${e.message}")
                throw e
            }
        }
    }
            /**
     * Create all database tables
     */
    private fun createTables() {
        try {
            connection?.createStatement()?.use { stmt ->
                // Bloodstains table
                stmt.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS bloodstains (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        victim_uuid TEXT NOT NULL,
                        victim_name TEXT NOT NULL,
                        killer_uuid TEXT,
                        killer_name TEXT,
                        world TEXT NOT NULL,
                        x REAL NOT NULL,
                        y REAL NOT NULL,
                        z REAL NOT NULL,
                        material TEXT NOT NULL,
                        inventory TEXT,
                        death_time TEXT NOT NULL,
                        cleaned BOOLEAN DEFAULT FALSE,
                        created_at TEXT DEFAULT CURRENT_TIMESTAMP
                    )
                """.trimIndent())
                
                // Trust table
                stmt.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS trust (
                        player_uuid TEXT PRIMARY KEY,
                        player_name TEXT NOT NULL,
                        trust_score INTEGER NOT NULL DEFAULT 0,
                        created_at TEXT DEFAULT CURRENT_TIMESTAMP,
                        updated_at TEXT DEFAULT CURRENT_TIMESTAMP
                    )
                """.trimIndent())
                
                // Trust history table
                stmt.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS trust_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        target_uuid TEXT NOT NULL,
                        target_name TEXT NOT NULL,
                        changer_uuid TEXT NOT NULL,
                        changer_name TEXT NOT NULL,
                        old_score INTEGER NOT NULL,
                        new_score INTEGER NOT NULL,
                        reason TEXT,
                        timestamp TEXT DEFAULT CURRENT_TIMESTAMP
                    )
                """.trimIndent())
                
                // Spawn protection table
                stmt.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS spawn_protection (
                        player_uuid TEXT PRIMARY KEY,
                        player_name TEXT NOT NULL,
                        protection_end_time TEXT NOT NULL,
                        is_active BOOLEAN DEFAULT TRUE,
                        created_at TEXT DEFAULT CURRENT_TIMESTAMP
                    )
                """.trimIndent())
                
                // Player statistics table
                stmt.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS player_stats (
                        player_uuid TEXT PRIMARY KEY,
                        player_name TEXT NOT NULL,
                        kills INTEGER DEFAULT 0,
                        deaths INTEGER DEFAULT 0,
                        current_killstreak INTEGER DEFAULT 0,
                        highest_killstreak INTEGER DEFAULT 0,
                        last_victim TEXT,
                        last_killer TEXT,
                        last_kill_time TEXT,
                        last_death_time TEXT,
                        playtime_minutes INTEGER DEFAULT 0,
                        last_seen TEXT DEFAULT CURRENT_TIMESTAMP,
                        created_at TEXT DEFAULT CURRENT_TIMESTAMP
                    )
                """.trimIndent())
                
                // Kill events table for detailed tracking
                stmt.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS kill_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        killer_uuid TEXT NOT NULL,
                        killer_name TEXT NOT NULL,
                        victim_uuid TEXT NOT NULL,
                        victim_name TEXT NOT NULL,
                        timestamp TEXT DEFAULT CURRENT_TIMESTAMP,
                        weapon TEXT,
                        world TEXT,
                        x REAL,
                        y REAL,
                        z REAL
                    )
                """.trimIndent())
            }
            
            logger.info("All database tables created successfully")
        } catch (e: SQLException) {
            logger.severe("Error creating tables: ${e.message}")
            throw e
        }
    }
}
