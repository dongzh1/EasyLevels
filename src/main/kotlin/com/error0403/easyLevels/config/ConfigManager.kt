package com.error0403.easyLevels.config

import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.FileConfiguration
import org.bukkit.plugin.java.JavaPlugin

class ConfigManager(private val plugin: JavaPlugin) {

    lateinit var config: FileConfiguration
        private set

    // 数据库
    var dbType = "sqlite"; private set
    var dbHost = "localhost"; private set
    var dbPort = 3306; private set
    var dbDatabase = "easylevels"; private set
    var dbUsername = "root"; private set
    var dbPassword = "password"; private set
    var dbTablePrefix = "el_"; private set
    var dbPoolSize = 10; private set

    // Redis
    var redisEnabled = false; private set
    var redisHost = "localhost"; private set
    var redisPort = 6379; private set
    var redisPassword = ""; private set
    var redisDatabase = 0; private set
    var redisKeyPrefix = "easylevels:"; private set
    var redisTtlMinutes = 10; private set
    var redisRenewSeconds = 60; private set

    // 同步
    var attributeScanEnabled = false; private set
    var attributeScanSeconds = 300; private set

    // 冷却（单位：秒）
    var cooldownKillSamePlayerEnabled = true; private set
    var cooldownKillSamePlayerSeconds = 300; private set

    var cooldownBreakSameBlockEnabled = true; private set
    var cooldownBreakSameBlockSeconds = 60; private set

    // 其他行为冷却：cooldown.<action>.enabled / cooldown.<action>.seconds
    var cooldownMilkEnabled = false; private set
    var cooldownMilkSeconds = 300; private set

    var cooldownPlaceBlockEnabled = false; private set
    var cooldownPlaceBlockSeconds = 1; private set

    var cooldownFishEnabled = false; private set
    var cooldownFishSeconds = 1; private set

    var cooldownTradeEnabled = false; private set
    var cooldownTradeSeconds = 1; private set

    var cooldownCraftEnabled = false; private set
    var cooldownCraftSeconds = 1; private set

    var cooldownEnchantEnabled = false; private set
    var cooldownEnchantSeconds = 1; private set

    var cooldownSmeltEnabled = false; private set
    var cooldownSmeltSeconds = 1; private set

    var cooldownBrewEnabled = false; private set
    var cooldownBrewSeconds = 10; private set

    var cooldownBreedEnabled = false; private set
    var cooldownBreedSeconds = 1; private set

    var cooldownShearEnabled = false; private set
    var cooldownShearSeconds = 1; private set

    // 设置
    var saveInterval = 300; private set
    var allowLevelDown = true; private set
    var showExpMessage = true; private set
    var debug = false; private set
    var language = "en"; private set

    fun load() {
        plugin.saveDefaultConfig()
        plugin.reloadConfig()
        config = plugin.config

        dbType = config.getString("database.type", "sqlite")!!.lowercase()
        dbHost = config.getString("database.host", "localhost")!!
        dbPort = config.getInt("database.port", 3306)
        dbDatabase = config.getString("database.database", "easylevels")!!
        dbUsername = config.getString("database.username", "root")!!
        dbPassword = config.getString("database.password", "password")!!
        dbTablePrefix = config.getString("database.table-prefix", "el_")!!
        dbPoolSize = config.getInt("database.pool-size", 10)

        redisEnabled = config.getBoolean("redis.enabled", false)
        redisHost = config.getString("redis.host", "localhost")!!
        redisPort = config.getInt("redis.port", 6379)
        redisPassword = config.getString("redis.password", "")!!
        redisDatabase = config.getInt("redis.database", 0)
        redisKeyPrefix = config.getString("redis.key-prefix", "easylevels:")!!
        redisTtlMinutes = config.getInt("redis.ttl-minutes", 10)
        redisRenewSeconds = config.getInt("redis.renew-seconds", 60)

        attributeScanEnabled = config.getBoolean("sync.attribute-scan-enabled", false)
        attributeScanSeconds = config.getInt("sync.attribute-scan-seconds", 300)

        // 兼容旧版：cooldown.kill-same-player / cooldown.break-same-block
        cooldownKillSamePlayerEnabled = config.getBoolean("cooldown.enable-kill-same-player", true)
        cooldownKillSamePlayerSeconds = config.getInt("cooldown.kill-same-player", 300)

        cooldownBreakSameBlockEnabled = config.getBoolean("cooldown.enable-break-same-block", true)
        cooldownBreakSameBlockSeconds = config.getInt("cooldown.break-same-block", 60)

        // 新增行为冷却
        readActionCooldown("milk").also {
            cooldownMilkEnabled = it.enabled
            cooldownMilkSeconds = it.seconds
        }
        readActionCooldown("place-block").also {
            cooldownPlaceBlockEnabled = it.enabled
            cooldownPlaceBlockSeconds = it.seconds
        }
        readActionCooldown("fish").also {
            cooldownFishEnabled = it.enabled
            cooldownFishSeconds = it.seconds
        }
        readActionCooldown("trade").also {
            cooldownTradeEnabled = it.enabled
            cooldownTradeSeconds = it.seconds
        }
        readActionCooldown("craft").also {
            cooldownCraftEnabled = it.enabled
            cooldownCraftSeconds = it.seconds
        }
        readActionCooldown("enchant").also {
            cooldownEnchantEnabled = it.enabled
            cooldownEnchantSeconds = it.seconds
        }
        readActionCooldown("smelt").also {
            cooldownSmeltEnabled = it.enabled
            cooldownSmeltSeconds = it.seconds
        }
        readActionCooldown("brew").also {
            cooldownBrewEnabled = it.enabled
            cooldownBrewSeconds = it.seconds
        }
        readActionCooldown("breed").also {
            cooldownBreedEnabled = it.enabled
            cooldownBreedSeconds = it.seconds
        }
        readActionCooldown("shear").also {
            cooldownShearEnabled = it.enabled
            cooldownShearSeconds = it.seconds
        }

        saveInterval = config.getInt("settings.save-interval", 300)
        language = config.getString("settings.language", "en")!!.lowercase()
        allowLevelDown = config.getBoolean("settings.allow-level-down", true)
        showExpMessage = config.getBoolean("settings.show-exp-message", true)
        debug = config.getBoolean("settings.debug", false)
    }

    private data class ActionCooldown(val enabled: Boolean, val seconds: Int)

    private fun readActionCooldown(action: String): ActionCooldown {
        val section: ConfigurationSection = config.getConfigurationSection("cooldown.$action")
            ?: return ActionCooldown(enabled = false, seconds = 1)

        val enabled = section.getBoolean("enabled", false)
        val seconds = section.getInt("seconds", 1)
        return ActionCooldown(enabled, seconds)
    }

    val isSQLite get() = dbType == "sqlite"
    val isMySQL get() = dbType == "mysql"
}
