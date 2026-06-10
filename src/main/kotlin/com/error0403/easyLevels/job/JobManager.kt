package com.error0403.easyLevels.job

import com.error0403.easyLevels.config.ExpSources
import com.error0403.easyLevels.config.JobConfig
import com.error0403.easyLevels.config.LevelReward
import com.error0403.easyLevels.config.WeaponConfig
import com.error0403.easyLevels.config.WeaponDamageConfig
import com.error0403.easyLevels.config.WeaponExpConfig
import com.error0403.easyLevels.config.WeaponMythicSkillConfig
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.plugin.java.JavaPlugin
import java.io.File
import java.util.logging.Level

class JobManager(private val plugin: JavaPlugin) {

    private val jobs = mutableMapOf<String, JobConfig>()

    fun load() {
        jobs.clear()
        val jobsFolder = File(plugin.dataFolder, "jobs")
        if (!jobsFolder.exists()) {
            jobsFolder.mkdirs()
            plugin.saveResource("jobs/farmer.yml", false)
        }

        val files = jobsFolder.listFiles { f -> f.extension == "yml" } ?: return
        for (file in files) {
            try {
                val jobId = file.nameWithoutExtension.lowercase()
                val config = YamlConfiguration.loadConfiguration(file)
                val job = parseJobConfig(jobId, config)
                jobs[jobId] = job
                plugin.logger.info("已加载职业: $jobId (${job.displayName})")
            } catch (e: Exception) {
                plugin.logger.log(Level.WARNING, "加载职业文件 ${file.name} 失败", e)
            }
        }
        plugin.logger.info("共加载 ${jobs.size} 个职业")
    }

    private fun parseJobConfig(jobId: String, config: YamlConfiguration): JobConfig {
        val displayName = config.getString("display-name", jobId)!!
        val description = config.getString("description", "")!!
        val maxLevel = config.getInt("max-level", 10)

        // 解析等级经验表
        val levels = mutableMapOf<Int, Long>()
        val levelsSection = config.getConfigurationSection("levels")
        if (levelsSection != null) {
            for (key in levelsSection.getKeys(false)) {
                levels[key.toInt()] = levelsSection.getLong(key)
            }
        }

        // 解析经验来源
        val expSources = parseExpSources(config)

        // 解析奖励
        val rewards = mutableMapOf<Int, LevelReward>()
        val rewardsSection = config.getConfigurationSection("rewards")
        if (rewardsSection != null) {
            for (levelKey in rewardsSection.getKeys(false)) {
                val level = levelKey.toIntOrNull() ?: continue
                val rewardSection = rewardsSection.getConfigurationSection(levelKey) ?: continue
                rewards[level] = parseLevelReward(rewardSection)
            }
        }

        return JobConfig(jobId, displayName, description, maxLevel, levels.toSortedMap(), expSources, parseWeapon(config), rewards)
    }

    private fun parseExpSources(config: YamlConfiguration): ExpSources {
        val section = config.getConfigurationSection("exp-sources")
            ?: return ExpSources()
        return ExpSources(
            custom = parseStringIntMap(section, "custom"),
            breakBlock = parseStringIntMap(section, "break-block"),
            placeBlock = parseStringIntMap(section, "place-block"),
            killEntity = parseStringIntMap(section, "kill-entity"),
            feedAnimal = parseStringIntMap(section, "feed-animal"),
            fish = parseStringIntMap(section, "fish"),
            craft = parseStringIntMap(section, "craft"),
            enchant = parseStringIntMap(section, "enchant"),
            brew = parseStringIntMap(section, "brew"),
            smelt = parseStringIntMap(section, "smelt"),
            trade = parseStringIntMap(section, "trade"),
            shear = parseStringIntMap(section, "shear"),
            milk = parseStringIntMap(section, "milk")
        )
    }

    private fun parseWeapon(config: YamlConfiguration): WeaponConfig {
        val section = config.getConfigurationSection("weapon") ?: return WeaponConfig()
        val expSection = section.getConfigurationSection("exp")
        val damageSection = section.getConfigurationSection("damage")
        val skills = mutableMapOf<String, WeaponMythicSkillConfig>()
        section.getConfigurationSection("mythic-skills")?.let { skillSection ->
            for (key in skillSection.getKeys(false)) {
                val current = skillSection.getConfigurationSection(key) ?: continue
                skills[key.lowercase()] = WeaponMythicSkillConfig(
                    enabled = current.getBoolean("enabled", false),
                    skill = current.getString("skill", "") ?: "",
                    minLevel = current.getInt("min-level", 1).coerceAtLeast(1),
                    chance = current.getDouble("chance", 0.0).coerceAtLeast(0.0),
                    cooldownSeconds = current.getInt("cooldown-seconds", 0).coerceAtLeast(0),
                    power = current.getDouble("power", 1.0)
                )
            }
        }
        return WeaponConfig(
            enabled = section.getBoolean("enabled", false),
            weapons = section.getStringList("weapons").map { it.uppercase() }.toSet(),
            exp = WeaponExpConfig(
                enabled = expSection?.getBoolean("enabled", false) ?: false,
                perFinalDamage = expSection?.getDouble("per-final-damage", 0.0) ?: 0.0,
                minExp = (expSection?.getInt("min-exp", 1) ?: 1).coerceAtLeast(0),
                maxExpPerHit = (expSection?.getInt("max-exp-per-hit", 16) ?: 16).coerceAtLeast(0),
                sameTargetCooldownMs = (expSection?.getLong("same-target-cooldown-ms", 700L) ?: 700L).coerceAtLeast(0L),
                playerTargetMultiplier = expSection?.getDouble("player-target-multiplier", 0.2) ?: 0.2
            ),
            damage = WeaponDamageConfig(
                enabled = damageSection?.getBoolean("enabled", false) ?: false,
                baseBonus = damageSection?.getDouble("base-bonus", 0.0) ?: 0.0,
                bonusPerLevel = damageSection?.getDouble("bonus-per-level", 0.0) ?: 0.0,
                maxBonus = damageSection?.getDouble("max-bonus", 0.0) ?: 0.0
            ),
            recursionGuardTicks = section.getInt("recursion-guard-ticks", 20).coerceAtLeast(0),
            mythicSkills = skills
        )
    }

    private fun parseStringIntMap(section: org.bukkit.configuration.ConfigurationSection, key: String): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        val sub = section.getConfigurationSection(key) ?: return result
        for (k in sub.getKeys(false)) {
            // 含 : 的 key 视为 CraftEngine 等自定义插件 ID，保留原样大小写
            val normalizedKey = if (k.contains(':')) k else k.uppercase()
            result[normalizedKey] = sub.getInt(k)
        }
        return result
    }

    private fun parseLevelReward(section: org.bukkit.configuration.ConfigurationSection): LevelReward {
        val commands = section.getStringList("commands")
        val money = section.getDouble("money", 0.0)
        val points = section.getInt("points", 0)
        val messages = section.getStringList("messages")
        val permissions = section.getStringList("permissions")

        val attributes = mutableMapOf<String, Double>()
        val attrSection = section.getConfigurationSection("attributes")
        if (attrSection != null) {
            for (key in attrSection.getKeys(false)) {
                attributes[key.uppercase()] = attrSection.getDouble(key)
            }
        }

        return LevelReward(commands, money, points, attributes, permissions, messages)
    }

    fun getJob(jobId: String): JobConfig? = jobs[jobId.lowercase()]

    fun getAllJobs(): Map<String, JobConfig> = jobs.toMap()

    fun getJobIds(): Set<String> = jobs.keys.toSet()

    /**
     * 根据当前经验计算应该在的等级
     */
    fun calculateLevel(jobConfig: JobConfig, exp: Long): Int {
        var resultLevel = 1
        for ((level, requiredExp) in jobConfig.levels) {
            if (exp >= requiredExp) {
                resultLevel = level
            } else {
                break
            }
        }
        return minOf(resultLevel, jobConfig.maxLevel)
    }

    /**
     * 获取指定等级所需的起始经验
     */
    fun getExpForLevel(jobConfig: JobConfig, level: Int): Long {
        return jobConfig.levels[level] ?: 0L
    }

    /**
     * 获取下一级所需经验
     */
    fun getNextLevelExp(jobConfig: JobConfig, currentLevel: Int): Long {
        val nextLevel = currentLevel + 1
        return jobConfig.levels[nextLevel] ?: Long.MAX_VALUE
    }
}
