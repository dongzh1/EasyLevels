package com.error0403.easyLevels.util

import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin

/**
 * 调度/线程适配层：业务代码只依赖这里。
 *
 * 语义约定：
 * - runAsync: 纯 IO/计算，不允许触碰 Bukkit 实体/世界 API
 * - runGlobal: 全局安全上下文（非 Folia: 主线程；Folia: GlobalRegion）
 * - runOnPlayer: 保证在 player 所属的实体线程（非 Folia: 主线程）
 */
interface SchedulerAdapter {
    fun runAsync(runnable: Runnable)

    fun runGlobal(runnable: Runnable)

    fun runGlobalTimer(
        periodTicks: Long,
        initialDelayTicks: Long = periodTicks,
        runnable: Runnable
    ): ScheduledHandle

    fun runAsyncTimer(
        periodTicks: Long,
        initialDelayTicks: Long = periodTicks,
        runnable: Runnable
    ): ScheduledHandle

    fun runOnPlayer(player: Player, runnable: Runnable)

    fun runOnPlayerLater(player: Player, delayTicks: Long, runnable: Runnable): ScheduledHandle

    /**
     * 仅用于 Bukkit API 安全读取（例如 Bukkit.getOnlinePlayers），
     * Folia 下会切到 GlobalRegion；非 Folia 下为主线程。
     */
    fun callGlobalRead(runnable: Runnable) {
        runGlobal(runnable)
    }
}

interface ScheduledHandle {
    fun cancel()
}

object SchedulerAdapters {

    /**
     * 运行时检测 Folia API（仅反射，不引入编译期依赖）。
     */
    fun create(plugin: JavaPlugin): SchedulerAdapter {
        val isFolia = hasFoliaSchedulerApi()
        return if (isFolia) {
            plugin.logger.info("Detected Folia scheduler: enabled")
            FoliaSchedulerAdapter(plugin)
        } else {
            plugin.logger.info("Using Bukkit scheduler mode")
            BukkitSchedulerAdapter(plugin)
        }
    }

    private fun hasFoliaSchedulerApi(): Boolean {
        return try {
            val bukkitClass = Bukkit::class.java
            // Paper/Folia 暴露在 Bukkit 上
            bukkitClass.methods.any { it.name == "getGlobalRegionScheduler" } ||
                bukkitClass.methods.any { it.name == "getAsyncScheduler" }
        } catch (_: Throwable) {
            false
        }
    }
}
