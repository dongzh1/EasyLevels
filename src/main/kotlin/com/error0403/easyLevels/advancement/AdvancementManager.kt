package com.error0403.easyLevels.advancement

import com.error0403.easyLevels.EasyLevels
import com.error0403.easyLevels.config.JobConfig
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.advancement.Advancement
import org.bukkit.entity.Player
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.logging.Level

class AdvancementManager(private val plugin: EasyLevels) {

    private val namespace = "easylevels"
    private val rootKey = NamespacedKey(namespace, "root")
    private val loadedKeys = linkedSetOf<NamespacedKey>()

    fun reload() {
        unload()
        if (!plugin.configManager.advancementsEnabled) return

        try {
            writeDataPack()
            load(rootKey, rootJson())
            for ((jobId, job) in plugin.jobManager.getAllJobs().toSortedMap()) {
                var parent = rootKey
                for (level in 1..job.maxLevel.coerceAtLeast(1)) {
                    val key = levelKey(jobId, level)
                    load(key, levelJson(jobId, job, level, parent))
                    parent = key
                }
            }

            if (plugin.configManager.advancementsReplaceVanilla) {
                hideVanillaProgressTabs()
            }

            plugin.logger.info("已注册 EasyLevels 职业进度页: ${loadedKeys.size} 个节点")
        } catch (e: Exception) {
            plugin.logger.log(Level.WARNING, "注册 EasyLevels 职业进度失败", e)
        }
    }

    fun unload() {
        for (key in loadedKeys.toList().asReversed()) {
            try {
                Bukkit.getUnsafe().removeAdvancement(key)
            } catch (_: Throwable) {
            }
        }
        loadedKeys.clear()
    }

    fun refreshPlayer(player: Player) {
        if (!plugin.configManager.advancementsEnabled) return
        if (!player.isOnline) return

        try {
            val rootNeedsFallback = !award(player, rootKey)
            val playerJobs = plugin.playerDataManager.getPlayerJobs(player.uniqueId)
            val grantTargets = mutableListOf<NamespacedKey>()

            for ((jobId, job) in plugin.jobManager.getAllJobs()) {
                val currentLevel = (playerJobs[jobId]?.level ?: 1).coerceIn(1, job.maxLevel.coerceAtLeast(1))
                for (level in 1..job.maxLevel.coerceAtLeast(1)) {
                    val key = levelKey(jobId, level)
                    if (level <= currentLevel) {
                        val done = award(player, key)
                        if (level == currentLevel && !done) {
                            grantTargets += key
                        }
                    } else {
                        revoke(player, key)
                    }
                }
            }
            runCommandFallback(player, rootNeedsFallback, grantTargets)
        } catch (e: Exception) {
            plugin.logger.log(Level.WARNING, "同步玩家 ${player.name} 的 EasyLevels 职业进度失败", e)
        }
    }

    private fun load(key: NamespacedKey, json: String) {
        if (Bukkit.getAdvancement(key) != null) return
        try {
            Bukkit.getUnsafe().removeAdvancement(key)
        } catch (_: Throwable) {
        }
        Bukkit.getUnsafe().loadAdvancement(key, json)
        loadedKeys += key
    }

    private fun writeDataPack() {
        val world = Bukkit.getWorlds().firstOrNull() ?: return
        val packFolder = File(world.worldFolder, "datapacks/easylevels_advancements")
        val dataFolder = File(packFolder, "data/$namespace/advancement")

        if (packFolder.exists()) {
            packFolder.deleteRecursively()
        }
        dataFolder.mkdirs()

        File(packFolder, "pack.mcmeta").writeText(
            """
                {
                  "pack": {
                    "pack_format": 81,
                    "supported_formats": [1, 999],
                    "description": "EasyLevels career advancements"
                  }
                }
            """.trimIndent(),
            StandardCharsets.UTF_8
        )

        File(dataFolder, "root.json").writeText(rootJson(), StandardCharsets.UTF_8)
        for ((jobId, job) in plugin.jobManager.getAllJobs()) {
            val jobFolder = File(dataFolder, "jobs/${safeKey(jobId)}")
            jobFolder.mkdirs()
            var parent = rootKey
            for (level in 1..job.maxLevel.coerceAtLeast(1)) {
                val key = levelKey(jobId, level)
                File(jobFolder, "level_$level.json").writeText(levelJson(jobId, job, level, parent), StandardCharsets.UTF_8)
                parent = key
            }
        }

        plugin.logger.info("已写入 EasyLevels 职业进度数据包: ${packFolder.path}")
    }

    private fun award(player: Player, key: NamespacedKey): Boolean {
        val advancement = Bukkit.getAdvancement(key) ?: return false
        val progress = player.getAdvancementProgress(advancement)
        for (criteria in progress.remainingCriteria) {
            progress.awardCriteria(criteria)
        }
        return progress.isDone
    }

    private fun revoke(player: Player, key: NamespacedKey) {
        val advancement = Bukkit.getAdvancement(key) ?: return
        val progress = player.getAdvancementProgress(advancement)
        for (criteria in progress.awardedCriteria) {
            progress.revokeCriteria(criteria)
        }
    }

    private fun runCommandFallback(player: Player, grantRoot: Boolean, grantTargets: List<NamespacedKey>) {
        if (!plugin.configManager.advancementsCommandFallback) return
        if (!grantRoot && grantTargets.isEmpty()) return
        val playerName = player.name
        if (!playerName.matches(Regex("[A-Za-z0-9_]{1,16}"))) return

        plugin.scheduler.runGlobal(Runnable {
            if (!player.isOnline) return@Runnable
            val console = Bukkit.getConsoleSender()
            if (grantRoot) {
                Bukkit.dispatchCommand(console, "minecraft:advancement grant $playerName only ${rootKey.namespace}:${rootKey.key}")
            }
            for (key in grantTargets.distinct()) {
                Bukkit.dispatchCommand(console, "minecraft:advancement grant $playerName until ${key.namespace}:${key.key}")
            }
        })
    }

    private fun rootJson(): String {
        return """
            {
              "display": {
                "icon": {"id": "${plugin.configManager.advancementsRootIcon}"},
                "title": {"text": "${json(plugin.configManager.advancementsRootTitle)}"},
                "description": {"text": "${json(plugin.configManager.advancementsRootDescription)}"},
                "background": "${json(plugin.configManager.advancementsBackground)}",
                "frame": "task",
                "show_toast": ${plugin.configManager.advancementsShowToast},
                "announce_to_chat": ${plugin.configManager.advancementsAnnounceChat},
                "hidden": false
              },
              "criteria": {"unlock": {"trigger": "minecraft:impossible"}}
            }
        """.trimIndent()
    }

    private fun levelJson(jobId: String, job: JobConfig, level: Int, parent: NamespacedKey): String {
        val displayName = plain(job.displayName).ifBlank { jobId }
        val requiredExp = plugin.jobManager.getExpForLevel(job, level)
        val nextExp = plugin.jobManager.getNextLevelExp(job, level)
        val description = if (nextExp == Long.MAX_VALUE) {
            "满级职业等级，当前等级起始经验 $requiredExp"
        } else {
            "当前等级起始经验 $requiredExp，下一级需要 $nextExp"
        }
        val icon = iconForJob(jobId)

        return """
            {
              "parent": "${parent.namespace}:${parent.key}",
              "display": {
                "icon": {"id": "$icon"},
                "title": {"text": "${json("$displayName Lv.$level")}"},
                "description": {"text": "${json(description)}"},
                "frame": "task",
                "show_toast": ${plugin.configManager.advancementsShowToast},
                "announce_to_chat": ${plugin.configManager.advancementsAnnounceChat},
                "hidden": false
              },
              "criteria": {"unlock": {"trigger": "minecraft:impossible"}}
            }
        """.trimIndent()
    }

    private fun levelKey(jobId: String, level: Int): NamespacedKey {
        return NamespacedKey(namespace, "jobs/${safeKey(jobId)}/level_$level")
    }

    private fun iconForJob(jobId: String): String {
        val configured = plugin.configManager.advancementJobIcons[jobId.lowercase(Locale.ROOT)]
        if (!configured.isNullOrBlank()) return normalizeMaterialKey(configured)

        val material = when (jobId.lowercase(Locale.ROOT)) {
            "farmer" -> Material.WHEAT
            "miner" -> Material.IRON_PICKAXE
            "lumberjack" -> Material.IRON_AXE
            "fisher" -> Material.FISHING_ROD
            "archer" -> Material.BOW
            "swordsman" -> Material.IRON_SWORD
            "merchant" -> Material.EMERALD
            "explorer" -> Material.COMPASS
            "mountainbreaker" -> Material.DIAMOND_PICKAXE
            else -> Material.EXPERIENCE_BOTTLE
        }
        return "minecraft:${material.name.lowercase(Locale.ROOT)}"
    }

    private fun normalizeMaterialKey(value: String): String {
        val key = value.lowercase(Locale.ROOT)
        return if (key.contains(':')) key else "minecraft:$key"
    }

    private fun safeKey(value: String): String {
        return value.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9_./-]"), "_")
    }

    private fun plain(value: String): String {
        return value
            .replace(Regex("<[^>]+>"), "")
            .replace(Regex("(?i)&[0-9a-fk-orx]"), "")
            .replace(Regex("§[0-9a-fk-orxA-FK-ORX]"), "")
            .trim()
    }

    private fun json(value: String): String {
        return buildString {
            for (ch in value) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
        }
    }

    private fun hideVanillaProgressTabs() {
        val prefixes = setOf("story/", "nether/", "end/", "adventure/", "husbandry/")
        val keys = Bukkit.advancementIterator().asSequence()
            .map(Advancement::getKey)
            .filter { it.namespace == "minecraft" && prefixes.any { prefix -> it.key.startsWith(prefix) } }
            .toList()
            .asReversed()

        var removed = 0
        for (key in keys) {
            try {
                if (Bukkit.getUnsafe().removeAdvancement(key)) removed++
            } catch (e: Throwable) {
                if (plugin.configManager.debug) {
                    plugin.logger.warning("隐藏原版进度失败: $key (${e.message})")
                }
            }
        }
        plugin.logger.info("已隐藏原版进度页 $removed 个节点，恢复需重启服务端或重载数据包")
    }
}
