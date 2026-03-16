package com.error0403.easyLevels

import com.error0403.easyLevels.command.EasyLevelsCommand
import com.error0403.easyLevels.config.ConfigManager
import com.error0403.easyLevels.config.LevelReward
import com.error0403.easyLevels.config.LangManager
import com.error0403.easyLevels.cooldown.CooldownManager
import com.error0403.easyLevels.database.DatabaseManager
import com.error0403.easyLevels.job.JobManager
import com.error0403.easyLevels.job.PlayerDataManager
import com.error0403.easyLevels.listener.*
import com.error0403.easyLevels.placeholder.EasyLevelsExpansion
import com.error0403.easyLevels.redis.RedisManager
import com.error0403.easyLevels.reward.RewardManager
import com.error0403.easyLevels.util.MessageUtil
import com.error0403.easyLevels.util.ScheduledHandle
import com.error0403.easyLevels.util.SchedulerAdapter
import com.error0403.easyLevels.util.SchedulerAdapters
import org.bukkit.Bukkit
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin
import java.util.UUID
import java.util.logging.Level

class EasyLevels : JavaPlugin() {

    lateinit var configManager: ConfigManager; private set
    lateinit var langManager: LangManager; private set
    lateinit var jobManager: JobManager; private set
    lateinit var databaseManager: DatabaseManager; private set
    lateinit var playerDataManager: PlayerDataManager; private set
    lateinit var cooldownManager: CooldownManager; private set
    lateinit var rewardManager: RewardManager; private set
    lateinit var redisManager: RedisManager; private set

    lateinit var scheduler: SchedulerAdapter; private set

    private var saveTask: ScheduledHandle? = null
    private var cleanupTask: ScheduledHandle? = null
    private var redisRenewTask: ScheduledHandle? = null
    private var attributeScanTask: ScheduledHandle? = null

    private var syncAttributes: Set<Attribute> = emptySet()

    override fun onEnable() {
        // 初始化配置
        configManager = ConfigManager(this)
        configManager.load()

        langManager = LangManager(this, configManager)
        langManager.load()

        MessageUtil.init()

        scheduler = SchedulerAdapters.create(this)

        jobManager = JobManager(this)
        jobManager.load()

        // 初始化数据库
        databaseManager = DatabaseManager(this, configManager)
        if (!databaseManager.init()) {
            logger.severe("数据库初始化失败，插件将被禁用！")
            server.pluginManager.disablePlugin(this)
            return
        }

        // 初始化 Redis（仅 MySQL 模式下有效）
        redisManager = RedisManager(this, configManager)
        if (configManager.isMySQL && configManager.redisEnabled) {
            if (!redisManager.init()) {
                logger.warning("Redis 初始化失败，跨服交接缓存将不可用")
            }
        } else if (configManager.isSQLite && configManager.redisEnabled) {
            logger.warning("SQLite 模式下 Redis 不生效，如需群组跨服请切换为 mysql")
        }

        playerDataManager = PlayerDataManager()
        cooldownManager = CooldownManager(configManager)

        rewardManager = RewardManager(this, scheduler, configManager, databaseManager, redisManager)
        rewardManager.onAttributesChanged = { player ->
            snapshotAndSyncAttributes(player)
        }
        rewardManager.init()

        // 收集需要同步的属性集合（只同步 rewards.attributes 中出现过的 Attribute）
        syncAttributes = collectSyncAttributes()

        // 注册事件监听器
        val pm = server.pluginManager
        pm.registerEvents(BlockListener(this), this)
        pm.registerEvents(EntityListener(this), this)
        pm.registerEvents(CraftListener(this), this)
        pm.registerEvents(FishListener(this), this)
        pm.registerEvents(TradeListener(this), this)
        pm.registerEvents(PlayerListener(this), this)

        // 注册指令
        getCommand("easylevels")?.let { cmd ->
            val executor = EasyLevelsCommand(this)
            cmd.setExecutor(executor)
            cmd.tabCompleter = executor
        }

        // 注册 PlaceholderAPI
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            EasyLevelsExpansion(this).register()
            logger.info("已注册 PlaceholderAPI 扩展")
        }

        // 定时异步保存任务
        val saveIntervalTicks = configManager.saveInterval * 20L
        saveTask = scheduler.runAsyncTimer(saveIntervalTicks, saveIntervalTicks, Runnable {
            saveAllData()
        })

        // 定时清理冷却缓存
        cleanupTask = scheduler.runAsyncTimer(6000L, 6000L, Runnable {
            cooldownManager.cleanup()
        })

        // Redis TTL 在线续期（群组服）
        if (redisManager.isEnabled) {
            val renewTicks = (configManager.redisRenewSeconds.coerceAtLeast(5) * 20L)
            redisRenewTask = scheduler.runGlobalTimer(renewTicks, renewTicks, Runnable {
                try {
                    // 只能在全局/主线程读取在线玩家列表
                    val uuids = Bukkit.getOnlinePlayers().map { it.uniqueId }
                    if (uuids.isEmpty()) return@Runnable

                    scheduler.runAsync(Runnable {
                        for (uuid in uuids) {
                            redisManager.renewPlayerTtl(uuid)
                        }
                    })
                } catch (e: Exception) {
                    logger.log(Level.WARNING, "Redis TTL 续期任务异常", e)
                }
            })
        }

        //（可选）属性扫描任务：捕捉其他插件修改 baseValue
        if (configManager.attributeScanEnabled) {
            val scanTicks = (configManager.attributeScanSeconds.coerceAtLeast(10) * 20L)
            attributeScanTask = scheduler.runGlobalTimer(scanTicks, scanTicks, Runnable {
                for (player in Bukkit.getOnlinePlayers()) {
                    scheduler.runOnPlayer(player, Runnable {
                        snapshotAndSyncAttributes(player)
                    })
                }
            })
        }

        // 加载在线玩家数据（热重载时）
        for (player in Bukkit.getOnlinePlayers()) {
            loadPlayerOnJoin(player)
        }

        logger.info("EasyLevels v${description.version} 已启用！")
    }

    override fun onDisable() {
        try { saveTask?.cancel() } catch (_: Exception) {}
        try { cleanupTask?.cancel() } catch (_: Exception) {}
        try { redisRenewTask?.cancel() } catch (_: Exception) {}
        try { attributeScanTask?.cancel() } catch (_: Exception) {}

        // 同步保存所有数据（关服时必须同步，不能异步）
        saveAllData()

        // 清理所有在线玩家的权限附件（Folia 下必须在实体线程）
        val online = Bukkit.getOnlinePlayers()
        if (online.isNotEmpty()) {
            for (player in online) {
                try {
                    scheduler.runOnPlayer(player, Runnable {
                        rewardManager.cleanupPlayer(player.uniqueId)
                    })
                } catch (e: Throwable) {
                    // disable 阶段可能不允许再调度：至少不要直接触碰玩家
                    logger.fine("Skip cleanupPlayer scheduling during disable: ${e.message}")
                }
            }
        }

        if (::redisManager.isInitialized) redisManager.close()
        if (::databaseManager.isInitialized) databaseManager.close()

        logger.info("EasyLevels 已禁用！")
    }

    fun reload() {
        configManager.load()
        langManager.load()
        jobManager.load()
        MessageUtil.init()
        rewardManager.init()
        syncAttributes = collectSyncAttributes()
    }

    // ==================== 核心经验/等级操作 ====================

    fun addExp(player: Player, jobId: String, amount: Long) {
        if (amount <= 0) return
        val jobConfig = jobManager.getJob(jobId) ?: return

        val data = playerDataManager.addExp(player.uniqueId, jobId, amount)
        val currentLevel = data.level

        if (configManager.showExpMessage) {
            langManager.sendMessage(player, "exp-gain", mapOf(
                "{amount}" to amount.toString(),
                "{job}" to jobConfig.displayName
            ))
        }

        val newLevel = jobManager.calculateLevel(jobConfig, data.exp)
        if (newLevel > currentLevel && newLevel <= jobConfig.maxLevel) {
            playerDataManager.setLevel(player.uniqueId, jobId, newLevel, data.exp)
            for (lvl in (currentLevel + 1)..newLevel) {
                langManager.sendMessage(player, "level-up", mapOf(
                    "{job}" to jobConfig.displayName,
                    "{level}" to lvl.toString()
                ))
                jobConfig.rewards[lvl]?.let { reward ->
                    scheduler.runOnPlayer(player, Runnable {
                        if (!player.isOnline) return@Runnable
                        rewardManager.grantReward(player, jobId, lvl, reward)
                    })
                }
            }
        } else if (newLevel >= jobConfig.maxLevel && currentLevel >= jobConfig.maxLevel) {
            val maxExp = jobManager.getExpForLevel(jobConfig, jobConfig.maxLevel)
            if (data.exp > maxExp) {
                playerDataManager.setExp(player.uniqueId, jobId, maxExp)
            }
        }

        val finalData = playerDataManager.getPlayerJobData(player.uniqueId, jobId) ?: return
        persistJobUpdateAsync(player.uniqueId, jobId, finalData.level, finalData.exp)
    }

    fun reduceExp(player: Player, jobId: String, amount: Long) {
        if (amount <= 0) return
        val jobConfig = jobManager.getJob(jobId) ?: return

        val currentData = playerDataManager.getPlayerJobData(player.uniqueId, jobId) ?: return
        val currentLevel = currentData.level
        var newExp = maxOf(0, currentData.exp - amount)

        if (!configManager.allowLevelDown) {
            val minExp = jobManager.getExpForLevel(jobConfig, currentLevel)
            newExp = maxOf(newExp, minExp)
            playerDataManager.setExp(player.uniqueId, jobId, newExp)
        } else {
            playerDataManager.setExp(player.uniqueId, jobId, newExp)
            val newLevel = jobManager.calculateLevel(jobConfig, newExp)
            if (newLevel < currentLevel) {
                playerDataManager.setLevel(player.uniqueId, jobId, newLevel, newExp)
                for (lvl in (newLevel + 1)..currentLevel) {
                    jobConfig.rewards[lvl]?.let { reward ->
                        scheduler.runOnPlayer(player, Runnable {
                            if (!player.isOnline) return@Runnable
                            rewardManager.revokeReward(player, jobId, lvl, reward)
                        })
                    }
                }
                langManager.sendMessage(player, "level-down", mapOf(
                    "{job}" to jobConfig.displayName,
                    "{level}" to newLevel.toString()
                ))
            }
        }

        val finalData = playerDataManager.getPlayerJobData(player.uniqueId, jobId) ?: return
        persistJobUpdateAsync(player.uniqueId, jobId, finalData.level, finalData.exp)
    }

    fun setExp(player: Player, jobId: String, amount: Long) {
        val jobConfig = jobManager.getJob(jobId) ?: return
        val currentData = playerDataManager.getPlayerJobData(player.uniqueId, jobId)
        val currentLevel = currentData?.level ?: 1
        val safeAmount = maxOf(0, amount)

        playerDataManager.setExp(player.uniqueId, jobId, safeAmount)
        val newLevel = jobManager.calculateLevel(jobConfig, safeAmount)

        if (newLevel != currentLevel) {
            playerDataManager.setLevel(player.uniqueId, jobId, newLevel, safeAmount)
            if (newLevel > currentLevel) {
                for (lvl in (currentLevel + 1)..newLevel) {
                    jobConfig.rewards[lvl]?.let { reward ->
                        scheduler.runOnPlayer(player, Runnable {
                            if (!player.isOnline) return@Runnable
                            rewardManager.grantReward(player, jobId, lvl, reward)
                        })
                    }
                }
            } else if (configManager.allowLevelDown) {
                for (lvl in (newLevel + 1)..currentLevel) {
                    jobConfig.rewards[lvl]?.let { reward ->
                        scheduler.runOnPlayer(player, Runnable {
                            if (!player.isOnline) return@Runnable
                            rewardManager.revokeReward(player, jobId, lvl, reward)
                        })
                    }
                }
            }
        }

        persistJobUpdateAsync(player.uniqueId, jobId, newLevel, safeAmount)
    }

    // ==================== Join / Quit 加载与落库 ====================

    fun loadPlayerOnJoin(player: Player) {
        val uuid = player.uniqueId
        val name = player.name

        scheduler.runAsync(Runnable {
            try {
                // jobs
                var jobs: Map<String, Pair<Int, Long>> = if (redisManager.isEnabled) {
                    redisManager.getCachedJobs(uuid)
                } else {
                    emptyMap()
                }

                if (jobs.isEmpty()) {
                    jobs = databaseManager.loadPlayerData(uuid)
                    if (redisManager.isEnabled) {
                        redisManager.cacheJobs(uuid, jobs)
                    }
                } else {
                    // 命中也要续期
                    redisManager.renewPlayerTtl(uuid)
                }

                // attrs
                var attrsJson: String? = if (redisManager.isEnabled) {
                    redisManager.getCachedAttrsJson(uuid)
                } else {
                    null
                }

                if (attrsJson == null) {
                    attrsJson = databaseManager.loadAttrSnapshotJson(uuid)
                    if (attrsJson != null && redisManager.isEnabled) {
                        redisManager.cacheAttrsJson(uuid, attrsJson)
                    }
                } else {
                    // 命中也要续期
                    redisManager.renewPlayerTtl(uuid)
                }

                for ((jobId, pair) in jobs) {
                    playerDataManager.setPlayerJobData(uuid, jobId, pair.first, pair.second)
                }

                val permissions = computePermissions(jobs)

                val p = Bukkit.getPlayer(uuid) ?: return@Runnable
                if (!p.isOnline) return@Runnable

                scheduler.runOnPlayer(p, Runnable {
                    if (!p.isOnline) return@Runnable

                    if (attrsJson != null) {
                        applyAttributeSnapshot(p, attrsJson)
                    }

                    if (permissions.isNotEmpty()) {
                        rewardManager.grantPermissions(p, permissions)
                    }
                })
            } catch (e: Exception) {
                logger.warning("加载玩家 $name 数据失败: ${e.message}")
            }
        })
    }

    // ==================== 数据保存 ====================

    fun savePlayerData(uuid: UUID) {
        val jobs = playerDataManager.getPlayerJobs(uuid)
        if (jobs.isEmpty()) return

        scheduler.runAsync(Runnable {
            try {
                val pairs = mutableMapOf<String, Pair<Int, Long>>()
                for ((jobId, data) in jobs) {
                    pairs[jobId] = Pair(data.level, data.exp)
                    if (data.dirty) {
                        databaseManager.savePlayerJobData(uuid, jobId, data.level, data.exp)
                        playerDataManager.markClean(uuid, jobId)
                    }
                }
                if (redisManager.isEnabled) {
                    redisManager.cacheJobs(uuid, pairs)
                    redisManager.renewPlayerTtl(uuid)
                }
            } catch (e: Exception) {
                logger.log(Level.WARNING, "保存玩家数据失败", e)
            }
        })
    }

    private fun saveAllData() {
        val dirtyData = playerDataManager.getDirtyData()
        for ((uuid, jobs) in dirtyData) {
            try {
                for ((jobId, data) in jobs) {
                    databaseManager.savePlayerJobData(uuid, jobId, data.level, data.exp)
                    playerDataManager.markClean(uuid, jobId)
                }
            } catch (e: Exception) {
                logger.log(Level.WARNING, "保存玩家数据失败", e)
            }
        }
        if (configManager.debug && dirtyData.isNotEmpty()) {
            logger.info("已保存 ${dirtyData.size} 个玩家的数据")
        }
    }

    fun persistJobUpdateAsync(uuid: UUID, jobId: String, level: Int, exp: Long) {
        scheduler.runAsync(Runnable {
            try {
                databaseManager.savePlayerJobData(uuid, jobId, level, exp)
                if (redisManager.isEnabled) {
                    redisManager.cacheJob(uuid, jobId, level, exp)
                    redisManager.renewPlayerTtl(uuid)
                }
            } catch (e: Exception) {
                logger.log(Level.WARNING, "保存玩家数据失败", e)
            }
        })
    }

    // ==================== 属性快照（跨服核心） ====================

    fun snapshotAndSyncAttributes(player: Player) {
        if (syncAttributes.isEmpty()) return

        val uuid = player.uniqueId
        val map = mutableMapOf<String, Double>()
        for (attr in syncAttributes) {
            val instance = player.getAttribute(attr) ?: continue
            map[attr.name] = instance.baseValue
        }

        val json = encodeAttrsJson(map)

        scheduler.runAsync(Runnable {
            try {
                databaseManager.saveAttrSnapshotJson(uuid, json)
                if (redisManager.isEnabled) {
                    redisManager.cacheAttrsJson(uuid, json)
                    redisManager.renewPlayerTtl(uuid)
                }
            } catch (e: Exception) {
                logger.log(Level.WARNING, "保存属性快照失败", e)
            }
        })
    }

    fun applyAttributeSnapshot(player: Player, json: String) {
        if (json.isBlank()) return
        val map = decodeAttrsJson(json)
        for ((attrName, value) in map) {
            try {
                val attr = Attribute.valueOf(attrName)
                val instance = player.getAttribute(attr) ?: continue
                if (instance.baseValue != value) {
                    instance.baseValue = value
                }
            } catch (_: IllegalArgumentException) {
                // ignore unknown attribute
            } catch (e: Exception) {
                logger.log(Level.WARNING, "对齐属性 $attrName 失败", e)
            }
        }
    }

    private fun collectSyncAttributes(): Set<Attribute> {
        val set = linkedSetOf<Attribute>()
        for ((jobId, job) in jobManager.getAllJobs()) {
            for ((level, reward) in job.rewards) {
                for (attrName in reward.attributes.keys) {
                    try {
                        set.add(Attribute.valueOf(attrName))
                    } catch (_: IllegalArgumentException) {
                        if (configManager.debug) {
                            logger.warning("职业 $jobId lvl=$level 配置了未知属性: $attrName")
                        }
                    }
                }
            }
        }
        if (configManager.debug) {
            logger.info("需要同步的属性数量: ${set.size} (${set.joinToString { it.name }})")
        }
        return set
    }

    private fun computePermissions(jobs: Map<String, Pair<Int, Long>>): Set<String> {
        val perms = linkedSetOf<String>()
        for ((jobId, pair) in jobs) {
            val level = pair.first
            val jobConfig = jobManager.getJob(jobId) ?: continue
            for (lvl in 1..level) {
                val reward: LevelReward = jobConfig.rewards[lvl] ?: continue
                perms.addAll(reward.permissions)
            }
        }
        return perms
    }

    private fun encodeAttrsJson(map: Map<String, Double>): String {
        val sb = StringBuilder()
        sb.append('{')
        var first = true
        for ((k, v) in map) {
            if (!first) sb.append(',')
            first = false
            sb.append('"').append(escapeJson(k)).append('"').append(':')
            sb.append(v)
        }
        sb.append('}')
        return sb.toString()
    }

    private fun decodeAttrsJson(json: String): Map<String, Double> {
        // 只支持扁平对象：{"ATTR":1.0,"ATTR2":2.0}
        val result = mutableMapOf<String, Double>()
        val regex = Regex("\"([^\"]+)\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?)")
        for (m in regex.findAll(json)) {
            val key = m.groupValues[1]
            val value = m.groupValues[2].toDoubleOrNull() ?: continue
            result[key] = value
        }
        return result
    }

    private fun escapeJson(s: String): String {
        return buildString {
            for (c in s) {
                when (c) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(c)
                }
            }
        }
    }
}
