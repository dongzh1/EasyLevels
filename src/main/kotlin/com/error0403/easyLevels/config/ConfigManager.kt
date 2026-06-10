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
    var cooldownExplorerContainerEnabled = true; private set
    var cooldownExplorerContainerSeconds = 21600; private set
    var cooldownExplorerTrialSpawnerEnabled = true; private set
    var cooldownExplorerTrialSpawnerSeconds = 21600; private set

    // 设置
    var saveInterval = 300; private set
    var allowLevelDown = true; private set
    var showExpMessage = true; private set
    var expMessageAggregateSeconds = 5; private set
    var expGainSoundEnabled = true; private set
    var expGainSoundType = "ENTITY_EXPERIENCE_ORB_PICKUP"; private set
    var expGainSoundVolume = 1.0f; private set
    var expGainSoundPitch = 1.0f; private set
    var levelUpSoundEnabled = true; private set
    var levelUpSoundType = "ENTITY_PLAYER_LEVELUP"; private set
    var levelUpSoundVolume = 1.0f; private set
    var levelUpSoundPitch = 1.0f; private set
    var debug = false; private set
    var language = "en"; private set

    // 进度界面（玩家按 L 打开的 Advancements）
    var advancementsEnabled = true; private set
    var advancementsReplaceVanilla = false; private set
    var advancementsShowToast = false; private set
    var advancementsAnnounceChat = false; private set
    var advancementsCommandFallback = true; private set
    var advancementsRootTitle = "EasyLevels 职业等级"; private set
    var advancementsRootDescription = "按职业查看你的等级进度"; private set
    var advancementsRootIcon = "minecraft:experience_bottle"; private set
    var advancementsBackground = "minecraft:textures/block/stone.png"; private set
    var advancementJobIcons: Map<String, String> = emptyMap(); private set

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
        readActionCooldown("explorer-container", true, 21600).also {
            cooldownExplorerContainerEnabled = it.enabled
            cooldownExplorerContainerSeconds = it.seconds
        }
        readActionCooldown("explorer-trial-spawner", true, 21600).also {
            cooldownExplorerTrialSpawnerEnabled = it.enabled
            cooldownExplorerTrialSpawnerSeconds = it.seconds
        }

        saveInterval = config.getInt("settings.save-interval", 300)
        language = config.getString("settings.language", "en")!!.lowercase()
        allowLevelDown = config.getBoolean("settings.allow-level-down", true)
        showExpMessage = config.getBoolean("settings.show-exp-message", true)
        expMessageAggregateSeconds = config.getInt("settings.exp-message-aggregate-seconds", 5)

        val expGainSound = config.getConfigurationSection("sound.exp-gain")
        expGainSoundEnabled = expGainSound?.getBoolean("enabled", true) ?: true
        expGainSoundType = expGainSound?.getString("type", "ENTITY_EXPERIENCE_ORB_PICKUP") ?: "ENTITY_EXPERIENCE_ORB_PICKUP"
        expGainSoundVolume = (expGainSound?.getDouble("volume", 1.0) ?: 1.0).toFloat()
        expGainSoundPitch = (expGainSound?.getDouble("pitch", 1.0) ?: 1.0).toFloat()

        val levelUpSound = config.getConfigurationSection("sound.level-up")
        levelUpSoundEnabled = levelUpSound?.getBoolean("enabled", true) ?: true
        levelUpSoundType = levelUpSound?.getString("type", "ENTITY_PLAYER_LEVELUP") ?: "ENTITY_PLAYER_LEVELUP"
        levelUpSoundVolume = (levelUpSound?.getDouble("volume", 1.0) ?: 1.0).toFloat()
        levelUpSoundPitch = (levelUpSound?.getDouble("pitch", 1.0) ?: 1.0).toFloat()

        debug = config.getBoolean("settings.debug", false)

        val advancementSection = config.getConfigurationSection("advancements")
        advancementsEnabled = advancementSection?.getBoolean("enabled", true) ?: true
        advancementsReplaceVanilla = advancementSection?.getBoolean("replace-vanilla", false) ?: false
        advancementsShowToast = advancementSection?.getBoolean("show-toast", false) ?: false
        advancementsAnnounceChat = advancementSection?.getBoolean("announce-chat", false) ?: false
        advancementsCommandFallback = advancementSection?.getBoolean("command-fallback", true) ?: true
        advancementsRootTitle = advancementSection?.getString("root-title", "EasyLevels 职业等级")
            ?: "EasyLevels 职业等级"
        advancementsRootDescription = advancementSection?.getString("root-description", "按职业查看你的等级进度")
            ?: "按职业查看你的等级进度"
        advancementsRootIcon = normalizeMaterialKey(
            advancementSection?.getString("root-icon", "minecraft:experience_bottle") ?: "minecraft:experience_bottle"
        )
        advancementsBackground = advancementSection?.getString("background", "minecraft:textures/block/stone.png")
            ?: "minecraft:textures/block/stone.png"

        val icons = mutableMapOf<String, String>()
        advancementSection?.getConfigurationSection("job-icons")?.let { section ->
            for (key in section.getKeys(false)) {
                val icon = section.getString(key) ?: continue
                icons[key.lowercase()] = normalizeMaterialKey(icon)
            }
        }
        advancementJobIcons = icons
    }

    private data class ActionCooldown(val enabled: Boolean, val seconds: Int)

    private fun readActionCooldown(action: String, defaultEnabled: Boolean = false, defaultSeconds: Int = 1): ActionCooldown {
        val section: ConfigurationSection = config.getConfigurationSection("cooldown.$action")
            ?: return ActionCooldown(enabled = defaultEnabled, seconds = defaultSeconds)

        val enabled = section.getBoolean("enabled", defaultEnabled)
        val seconds = section.getInt("seconds", defaultSeconds)
        return ActionCooldown(enabled, seconds)
    }

    private fun normalizeMaterialKey(value: String): String {
        val key = value.lowercase()
        return if (key.contains(':')) key else "minecraft:$key"
    }

    val isSQLite get() = dbType == "sqlite"
    val isMySQL get() = dbType == "mysql"
}
