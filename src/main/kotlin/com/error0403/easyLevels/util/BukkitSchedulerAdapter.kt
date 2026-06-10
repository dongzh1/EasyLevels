package com.error0403.easyLevels.util

import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.scheduler.BukkitTask

class BukkitSchedulerAdapter(private val plugin: JavaPlugin) : SchedulerAdapter {

    override fun runAsync(runnable: Runnable) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, runnable)
    }

    override fun runGlobal(runnable: Runnable) {
        if (Bukkit.isPrimaryThread()) {
            runnable.run()
            return
        }
        Bukkit.getScheduler().runTask(plugin, runnable)
    }

    override fun runGlobalTimer(periodTicks: Long, initialDelayTicks: Long, runnable: Runnable): ScheduledHandle {
        val task = Bukkit.getScheduler().runTaskTimer(plugin, runnable, initialDelayTicks, periodTicks)
        return BukkitTaskHandle(task)
    }

    override fun runAsyncTimer(periodTicks: Long, initialDelayTicks: Long, runnable: Runnable): ScheduledHandle {
        val task = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, runnable, initialDelayTicks, periodTicks)
        return BukkitTaskHandle(task)
    }

    override fun runOnPlayer(player: Player, runnable: Runnable) {
        // Bukkit 没有 region/thread 概念：统一切回主线程
        runGlobal(runnable)
    }

    override fun runOnPlayerLater(player: Player, delayTicks: Long, runnable: Runnable): ScheduledHandle {
        val task = Bukkit.getScheduler().runTaskLater(plugin, runnable, delayTicks.coerceAtLeast(0))
        return BukkitTaskHandle(task)
    }

    private class BukkitTaskHandle(private val task: BukkitTask) : ScheduledHandle {
        override fun cancel() {
            try {
                task.cancel()
            } catch (_: Throwable) {
            }
        }
    }
}
