package com.error0403.easyLevels

import com.error0403.easyLevels.advancement.AdvancementManager
import com.error0403.easyLevels.command.EasyLevelsCommand
import com.error0403.easyLevels.config.ConfigManager
import com.error0403.easyLevels.config.LevelReward
import com.error0403.easyLevels.config.LangManager
import com.error0403.easyLevels.cooldown.CooldownManager
import com.error0403.easyLevels.database.DatabaseManager
import com.error0403.easyLevels.job.JobManager
import com.error0403.easyLevels.job.PlayerDataManager
import com.error0403.easyLevels.listener.*
import com.error0403.easyLevels.menu.MenuManager
import com.error0403.easyLevels.notify.ExpNotificationManager
import com.error0403.easyLevels.placeholder.EasyLevelsExpansion
import com.error0403.easyLevels.redis.RedisManager
import com.error0403.easyLevels.reward.RewardManager
import com.error0403.easyLevels.util.MessageUtil
import com.error0403.easyLevels.util.ScheduledHandle
import com.error0403.easyLevels.util.SchedulerAdapter
import com.error0403.easyLevels.util.SchedulerAdapters
import com.error0403.easyLevels.util.VersionUtil
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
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
    lateinit var expNotificationManager: ExpNotificationManager; private set
    lateinit var menuManager: MenuManager; private set
    lateinit var advancementManager: AdvancementManager; private set

    lateinit var scheduler: SchedulerAdapter; private set

    private var saveTask: ScheduledHandle? = null
    private var cleanupTask: ScheduledHandle? = null
    private var redisRenewTask: ScheduledHandle? = null

    // 追踪每个玩家当前由 EasyLevels 应用的属性增量，用于状态刷新和清理
    private val appliedAttributes = ConcurrentHashMap<UUID, Map<String, Double>>()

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

        advancementManager = AdvancementManager(this)
        advancementManager.reload()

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
        rewardManager.init()

        expNotificationManager = ExpNotificationManager(this)
        menuManager = MenuManager(this)
        menuManager.load()

        // 注册事件监听器
        val pm = server.pluginManager
        pm.registerEvents(BlockListener(this), this)
        pm.registerEvents(EntityListener(this), this)
        pm.registerEvents(CraftListener(this), this)
        pm.registerEvents(FishListener(this), this)
        pm.registerEvents(TradeListener(this), this)
        pm.registerEvents(PlayerListener(this), this)
        pm.registerEvents(ExplorerListener(this), this)
        pm.registerEvents(WeaponListener(this), this)
        pm.registerEvents(menuManager, this)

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
        startSaveTask()

        // 定时清理冷却缓存
        cleanupTask = scheduler.runAsyncTimer(6000L, 6000L, Runnable {
            cooldownManager.cleanup()
        })

        // Redis TTL 在线续期（群组服）
        startRedisRenewTask()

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
        if (::expNotificationManager.isInitialized) {
            expNotificationManager.shutdown()
        }
        if (::advancementManager.isInitialized) {
            advancementManager.unload()
        }

        // 同步保存所有数据（关服时必须同步，不能异步）
        if (::playerDataManager.isInitialized) saveAllData()

        // 清理所有在线玩家的权限附件和属性 modifier（Folia 下必须在实体线程）
        if (::rewardManager.isInitialized && ::scheduler.isInitialized) {
            val online = Bukkit.getOnlinePlayers()
            if (online.isNotEmpty()) {
                for (player in online) {
                    try {
                        scheduler.runOnPlayer(player, Runnable {
                            cleanupPlayerAttributes(player)
                            rewardManager.cleanupPlayer(player.uniqueId)
                        })
                    } catch (e: Throwable) {
                        logger.fine("Skip cleanupPlayer scheduling during disable: ${e.message}")
                    }
                }
            }
        }

        if (::redisManager.isInitialized) redisManager.close()
        if (::databaseManager.isInitialized) databaseManager.close()

        logger.info("EasyLevels 已禁用！")
    }

    fun reload() {
        // 1. 重新加载配置
        configManager.load()
        langManager.load()
        jobManager.load()
        if (::advancementManager.isInitialized) {
            advancementManager.reload()
        }
        MessageUtil.init()
        rewardManager.init()
        menuManager.load()

        // 2. 重新初始化 Redis
        if (::redisManager.isInitialized) redisManager.close()
        redisManager = RedisManager(this, configManager)
        if (configManager.isMySQL && configManager.redisEnabled) {
            if (!redisManager.init()) {
                logger.warning("Redis 初始化失败，跨服交接缓存将不可用")
            }
        } else if (configManager.isSQLite && configManager.redisEnabled) {
            logger.warning("SQLite 模式下 Redis 不生效，如需群组跨服请切换为 mysql")
        }

        // 3. 重启定时保存任务（使用新的 saveInterval）
        try { saveTask?.cancel() } catch (_: Exception) {}
        startSaveTask()

        // 4. 重启 Redis 续期任务
        try { redisRenewTask?.cancel() } catch (_: Exception) {}
        startRedisRenewTask()

        // 5. 在同一个玩家线程任务里清理旧状态并应用新状态
        for (player in Bukkit.getOnlinePlayers()) {
            scheduler.runOnPlayer(player, Runnable {
                if (!player.isOnline) return@Runnable
                val uuid = player.uniqueId
                cleanupPlayerAttributes(player)
                rewardManager.cleanupPlayer(uuid)
                val jobs = playerDataManager.getPlayerJobs(player.uniqueId)
                    .mapValues { (_, data) -> Pair(data.level, data.exp) }
                val attrs = computeAttributes(jobs)
                val perms = computePermissions(jobs)
                applyAttributes(player, attrs)
                if (perms.isNotEmpty()) {
                    rewardManager.grantPermissions(player, perms)
                }
                advancementManager.refreshPlayer(player)
                scheduleAdvancementRefresh(player)
            })
        }

    }

    // ==================== 核心经验/等级操作 ====================

    fun addExp(player: Player, jobId: String, amount: Long) {
        if (amount <= 0) return
        val jobConfig = jobManager.getJob(jobId) ?: return

        val data = playerDataManager.addExp(player.uniqueId, jobId, amount)
        val currentLevel = data.level

        expNotificationManager.onExpGain(player, jobConfig.displayName, amount)

        val newLevel = jobManager.calculateLevel(jobConfig, data.exp)
        if (newLevel > currentLevel) {
            playerDataManager.setLevel(player.uniqueId, jobId, newLevel, data.exp)
            expNotificationManager.playLevelUpSound(player)
            scheduler.runOnPlayer(player, Runnable {
                if (!player.isOnline) return@Runnable
                for (lvl in (currentLevel + 1)..newLevel) {
                    langManager.sendMessage(player, "level-up", mapOf(
                        "{job}" to jobConfig.displayName,
                        "{level}" to lvl.toString()
                    ))
                    jobConfig.rewards[lvl]?.let { reward ->
                        rewardManager.grantReward(player, jobId, lvl, reward)
                    }
                }
                refreshPlayerState(player)
            })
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
                scheduler.runOnPlayer(player, Runnable {
                    if (!player.isOnline) return@Runnable
                    langManager.sendMessage(player, "level-down", mapOf(
                        "{job}" to jobConfig.displayName,
                        "{level}" to newLevel.toString()
                    ))
                    refreshPlayerState(player)
                })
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
            scheduler.runOnPlayer(player, Runnable {
                if (!player.isOnline) return@Runnable
                if (newLevel > currentLevel) {
                    for (lvl in (currentLevel + 1)..newLevel) {
                        jobConfig.rewards[lvl]?.let { reward ->
                            rewardManager.grantReward(player, jobId, lvl, reward)
                        }
                    }
                }
                refreshPlayerState(player)
            })
        }

        persistJobUpdateAsync(player.uniqueId, jobId, newLevel, safeAmount)
    }

    fun grantCustomExp(player: Player, source: String) {
        if (source.isBlank()) return
        for ((jobId, jobConfig) in jobManager.getAllJobs()) {
            if (!player.hasPermission("easylevels.jobs.$jobId")) continue
            val exp = jobConfig.expSources.custom[source]
                ?: jobConfig.expSources.custom[source.uppercase()]
                ?: jobConfig.expSources.custom["ANY"]
                ?: continue
            addExp(player, jobId, exp.toLong())
        }
    }

    // ==================== 玩家状态刷新（属性 + 权限全量重算） ====================

    /**
     * 根据玩家当前所有职业等级，全量重算并应用属性和权限。
     * 用于升级、降级、reload 等场景，确保状态始终与配置一致。
     */
    fun refreshPlayerState(player: Player) {
        val uuid = player.uniqueId
        val jobs = playerDataManager.getPlayerJobs(uuid)
            .mapValues { (_, data) -> Pair(data.level, data.exp) }

        // 属性：清理旧 modifier → 应用当前等级应有的 modifier
        val newAttrs = computeAttributes(jobs)
        applyAttributes(player, newAttrs)

        // 权限：清理旧附件 → 重新授予
        rewardManager.cleanupPlayer(uuid)
        val perms = computePermissions(jobs)
        if (perms.isNotEmpty()) {
            rewardManager.grantPermissions(player, perms)
        }

        advancementManager.refreshPlayer(player)
    }

    fun scheduleAdvancementRefresh(player: Player) {
        if (!::advancementManager.isInitialized) return
        for (delay in listOf(40L, 100L, 200L)) {
            scheduler.runOnPlayerLater(player, delay, Runnable {
                if (!player.isOnline) return@Runnable
                advancementManager.refreshPlayer(player)
            })
        }
    }

    fun cleanupPlayerAttributes(uuid: UUID) {
        appliedAttributes.remove(uuid)
    }

    fun cleanupPlayerAttributes(player: Player) {
        appliedAttributes.remove(player.uniqueId)
        VersionUtil.clearAllPluginAttributes(player)
    }

    // ==================== Join / Quit 加载与落库 ====================

    fun loadPlayerOnJoin(player: Player) {
        val uuid = player.uniqueId
        val name = player.name

        scheduler.runAsync(Runnable {
            try {
                // 加载 jobs 数据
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
                    redisManager.renewPlayerTtl(uuid)
                }

                for ((jobId, pair) in jobs) {
                    playerDataManager.setPlayerJobData(uuid, jobId, pair.first, pair.second)
                }

                // 根据等级和 reward 配置计算属性增量与权限
                val attributes = computeAttributes(jobs)
                val permissions = computePermissions(jobs)

                val p = Bukkit.getPlayer(uuid) ?: return@Runnable
                if (!p.isOnline) return@Runnable

                scheduler.runOnPlayer(p, Runnable {
                    if (!p.isOnline) return@Runnable

                    // 应用属性增量 modifier（不修改 baseValue，避免跨服/重进服重复叠加）
                    applyAttributes(p, attributes)

                    if (permissions.isNotEmpty()) {
                        rewardManager.grantPermissions(p, permissions)
                    }
                    advancementManager.refreshPlayer(p)
                    scheduleAdvancementRefresh(p)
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
        val dirtyData = playerDataManager.getDirtyDataAndMarkClean()
        for ((uuid, jobs) in dirtyData) {
            try {
                for ((jobId, data) in jobs) {
                    databaseManager.savePlayerJobData(uuid, jobId, data.level, data.exp)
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

    // ==================== 定时任务管理 ====================

    private fun startSaveTask() {
        val saveIntervalTicks = configManager.saveInterval * 20L
        saveTask = scheduler.runAsyncTimer(saveIntervalTicks, saveIntervalTicks, Runnable {
            saveAllData()
        })
    }

    private fun startRedisRenewTask() {
        if (!redisManager.isEnabled) return
        val renewTicks = (configManager.redisRenewSeconds.coerceAtLeast(5) * 20L)
        redisRenewTask = scheduler.runGlobalTimer(renewTicks, renewTicks, Runnable {
            try {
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

    // ==================== 属性计算（增量模式） ====================

    /**
     * 根据玩家的所有职业等级，计算 reward 中配置的属性增量之和。
     */
    private fun computeAttributes(jobs: Map<String, Pair<Int, Long>>): Map<String, Double> {
        val attrs = mutableMapOf<String, Double>()
        for ((jobId, pair) in jobs) {
            val level = pair.first
            val jobConfig = jobManager.getJob(jobId) ?: continue
            for (lvl in 1..level) {
                val reward: LevelReward = jobConfig.rewards[lvl] ?: continue
                for ((attrName, attrValue) in reward.attributes) {
                    attrs[attrName] = (attrs[attrName] ?: 0.0) + attrValue
                }
            }
        }
        return attrs
    }

    /**
     * 将计算出的属性增量作为 EasyLevels 专属 modifier 应用到玩家身上。
     */
    private fun applyAttributes(player: Player, attributes: Map<String, Double>) {
        VersionUtil.clearAllPluginAttributes(player)
        for ((attrName, amount) in attributes) {
            VersionUtil.setPluginAttribute(player, attrName, amount)
        }
        if (attributes.isEmpty()) {
            appliedAttributes.remove(player.uniqueId)
        } else {
            appliedAttributes[player.uniqueId] = attributes
        }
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
}
