package com.error0403.easyLevels.database

import com.error0403.easyLevels.config.ConfigManager
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.bukkit.plugin.java.JavaPlugin
import java.io.File
import java.sql.Connection
import java.util.*
import java.util.logging.Level

class DatabaseManager(private val plugin: JavaPlugin, private val configManager: ConfigManager) {

    private lateinit var dataSource: HikariDataSource
    private val prefix get() = configManager.dbTablePrefix
    private val isSQLite get() = configManager.isSQLite

    fun init(): Boolean {
        return try {
            val hikariConfig = HikariConfig()

            if (isSQLite) {
                val dbFile = File(plugin.dataFolder, "data.db")
                hikariConfig.jdbcUrl = "jdbc:sqlite:${dbFile.absolutePath}"
                hikariConfig.driverClassName = "org.sqlite.JDBC"
                hikariConfig.maximumPoolSize = 1 // SQLite 单连接
                hikariConfig.connectionTestQuery = "SELECT 1"
            } else {
                hikariConfig.jdbcUrl = "jdbc:mysql://${configManager.dbHost}:${configManager.dbPort}/${configManager.dbDatabase}" +
                        "?useSSL=false&allowPublicKeyRetrieval=true&autoReconnect=true&useUnicode=true&characterEncoding=UTF-8"
                hikariConfig.username = configManager.dbUsername
                hikariConfig.password = configManager.dbPassword
                hikariConfig.maximumPoolSize = configManager.dbPoolSize
                hikariConfig.minimumIdle = 2
                hikariConfig.idleTimeout = 60000
                hikariConfig.connectionTimeout = 10000
                hikariConfig.maxLifetime = 1800000
                hikariConfig.addDataSourceProperty("cachePrepStmts", "true")
                hikariConfig.addDataSourceProperty("prepStmtCacheSize", "250")
                hikariConfig.addDataSourceProperty("prepStmtCacheSqlLimit", "2048")
            }

            dataSource = HikariDataSource(hikariConfig)
            createTables()
            plugin.logger.info("数据库已连接 (${if (isSQLite) "SQLite" else "MySQL"})")
            true
        } catch (e: Exception) {
            plugin.logger.log(Level.SEVERE, "数据库连接失败", e)
            false
        }
    }

    private fun createTables() {
        getConnection().use { conn ->
            conn.createStatement().use { stmt ->
                if (isSQLite) {
                    stmt.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS ${prefix}player_data (
                            uuid TEXT NOT NULL,
                            job TEXT NOT NULL,
                            level INTEGER NOT NULL DEFAULT 1,
                            exp INTEGER NOT NULL DEFAULT 0,
                            PRIMARY KEY (uuid, job)
                        )
                    """.trimIndent())
                } else {
                    stmt.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS ${prefix}player_data (
                            uuid VARCHAR(36) NOT NULL,
                            job VARCHAR(64) NOT NULL,
                            level INT NOT NULL DEFAULT 1,
                            exp BIGINT NOT NULL DEFAULT 0,
                            PRIMARY KEY (uuid, job)
                        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                    """.trimIndent())
                }
            }
        }
    }

    fun getConnection(): Connection = dataSource.connection

    // ==================== 玩家数据 ====================

    fun loadPlayerData(uuid: UUID): Map<String, Pair<Int, Long>> {
        val result = mutableMapOf<String, Pair<Int, Long>>()
        getConnection().use { conn ->
            conn.prepareStatement("SELECT job, level, exp FROM ${prefix}player_data WHERE uuid = ?").use { stmt ->
                stmt.setString(1, uuid.toString())
                val rs = stmt.executeQuery()
                while (rs.next()) {
                    result[rs.getString("job")] = Pair(rs.getInt("level"), rs.getLong("exp"))
                }
            }
        }
        return result
    }

    fun savePlayerJobData(uuid: UUID, job: String, level: Int, exp: Long) {
        getConnection().use { conn ->
            if (isSQLite) {
                conn.prepareStatement("""
                    INSERT OR REPLACE INTO ${prefix}player_data (uuid, job, level, exp)
                    VALUES (?, ?, ?, ?)
                """.trimIndent()).use { stmt ->
                    stmt.setString(1, uuid.toString())
                    stmt.setString(2, job)
                    stmt.setInt(3, level)
                    stmt.setLong(4, exp)
                    stmt.executeUpdate()
                }
            } else {
                conn.prepareStatement("""
                    INSERT INTO ${prefix}player_data (uuid, job, level, exp)
                    VALUES (?, ?, ?, ?)
                    AS new ON DUPLICATE KEY UPDATE level = new.level, exp = new.exp
                """.trimIndent()).use { stmt ->
                    stmt.setString(1, uuid.toString())
                    stmt.setString(2, job)
                    stmt.setInt(3, level)
                    stmt.setLong(4, exp)
                    stmt.executeUpdate()
                }
            }
        }
    }

    fun close() {
        if (::dataSource.isInitialized && !dataSource.isClosed) {
            dataSource.close()
        }
    }
}
