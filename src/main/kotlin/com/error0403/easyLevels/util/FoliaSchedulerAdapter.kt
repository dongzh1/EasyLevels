package com.error0403.easyLevels.util

import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import org.bukkit.plugin.java.JavaPlugin
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.function.Consumer

/**
 * 通过反射对接 Paper/Folia Scheduler API，避免编译期依赖。
 */
class FoliaSchedulerAdapter(private val plugin: JavaPlugin) : SchedulerAdapter {

    private val globalRegionScheduler: Any = reflectBukkitScheduler("getGlobalRegionScheduler")
    private val asyncScheduler: Any = reflectBukkitScheduler("getAsyncScheduler")

    private val cancelMethodCache = ConcurrentHashMap<Class<*>, Method>()

    override fun runAsync(runnable: Runnable) {
        // AsyncScheduler#runNow(plugin, consumer)
        val task = invokeFirst(
            target = asyncScheduler,
            names = listOf("runNow", "run"),
            argSets = listOf(
                arrayOf(plugin as Plugin, consumerOf(runnable))
            )
        )
        // ignore handle
        task ?: plugin.logger.fine("AsyncScheduler.runNow not invoked (no matching method)")
    }

    override fun runGlobal(runnable: Runnable) {
        // GlobalRegionScheduler#run(plugin, consumer)
        val ok = invokeFirst(
            target = globalRegionScheduler,
            names = listOf("run", "execute"),
            argSets = listOf(
                arrayOf(plugin as Plugin, consumerOf(runnable))
            )
        )
        if (ok == null) {
            // 最后兜底：如果反射失败，退回 Bukkit Scheduler sync（仍避免直接调用未知方法）
            Bukkit.getScheduler().runTask(plugin, runnable)
        }
    }

    override fun runGlobalTimer(periodTicks: Long, initialDelayTicks: Long, runnable: Runnable): ScheduledHandle {
        val consumer = consumerOf(runnable)
        val periodMs = ticksToMillis(periodTicks)
        val delayMs = ticksToMillis(initialDelayTicks)

        val task = invokeFirst(
            target = globalRegionScheduler,
            names = listOf("runAtFixedRate", "scheduleAtFixedRate", "runTimer"),
            argSets = listOf(
                // TimeUnit 版本（AsyncScheduler 常见；GlobalRegionScheduler 未来也可能提供）
                arrayOf(plugin as Plugin, consumer, delayMs, periodMs, TimeUnit.MILLISECONDS),
                // tick 版本（Global/Entity scheduler 常见）
                arrayOf(plugin as Plugin, consumer, initialDelayTicks, periodTicks)
            )
        )

        return ReflectScheduledHandle(task)
    }

    override fun runAsyncTimer(periodTicks: Long, initialDelayTicks: Long, runnable: Runnable): ScheduledHandle {
        val consumer = consumerOf(runnable)
        val periodMs = ticksToMillis(periodTicks)
        val delayMs = ticksToMillis(initialDelayTicks)

        val task = invokeFirst(
            target = asyncScheduler,
            names = listOf("runAtFixedRate", "scheduleAtFixedRate", "runTimer"),
            argSets = listOf(
                arrayOf(plugin as Plugin, consumer, delayMs, periodMs, TimeUnit.MILLISECONDS),
                // 少数实现可能仍接受 tick
                arrayOf(plugin as Plugin, consumer, initialDelayTicks, periodTicks)
            )
        )

        return ReflectScheduledHandle(task)
    }

    override fun runOnPlayer(player: Player, runnable: Runnable) {
        val scheduler = try {
            player.javaClass.getMethod("getScheduler").invoke(player)
        } catch (e: Throwable) {
            // 若没有实体调度器，退回全局（理论上不会发生在 Folia）
            plugin.logger.fine("Player.getScheduler not found: ${e.message}")
            runGlobal(runnable)
            return
        }

        val ok = invokeFirst(
            target = scheduler,
            names = listOf("run", "execute"),
            argSets = listOf(
                arrayOf(plugin as Plugin, consumerOf(runnable))
            )
        )

        if (ok == null) {
            // 最后兜底
            runGlobal(runnable)
        }
    }

    override fun runOnPlayerLater(player: Player, delayTicks: Long, runnable: Runnable): ScheduledHandle {
        val scheduler = try {
            player.javaClass.getMethod("getScheduler").invoke(player)
        } catch (e: Throwable) {
            plugin.logger.fine("Player.getScheduler not found: ${e.message}")
            return runGlobalLater(delayTicks, runnable)
        }

        val task = invokeFirst(
            target = scheduler,
            names = listOf("runDelayed", "schedule", "runLater"),
            argSets = listOf(
                arrayOf(plugin as Plugin, consumerOf(runnable), delayTicks.coerceAtLeast(1)),
                arrayOf(plugin as Plugin, consumerOf(runnable), null, delayTicks.coerceAtLeast(1))
            )
        )

        return if (task != null) ReflectScheduledHandle(task) else runGlobalLater(delayTicks, runnable)
    }

    private fun runGlobalLater(delayTicks: Long, runnable: Runnable): ScheduledHandle {
        val task = invokeFirst(
            target = globalRegionScheduler,
            names = listOf("runDelayed", "schedule", "runLater"),
            argSets = listOf(
                arrayOf(plugin as Plugin, consumerOf(runnable), delayTicks.coerceAtLeast(1)),
                arrayOf(plugin as Plugin, consumerOf(runnable), null, delayTicks.coerceAtLeast(1))
            )
        )
        return ReflectScheduledHandle(task)
    }

    private fun reflectBukkitScheduler(methodName: String): Any {
        val method = Bukkit::class.java.methods.firstOrNull { it.name == methodName }
            ?: error("Bukkit.$methodName not found")
        return method.invoke(null)
    }

    private fun ticksToMillis(ticks: Long): Long = ticks.coerceAtLeast(0) * 50L

    private fun consumerOf(runnable: Runnable): Consumer<Any?> {
        return Consumer { _ ->
            try {
                runnable.run()
            } catch (t: Throwable) {
                plugin.logger.warning("Scheduler task threw: ${t.message}")
            }
        }
    }

    private fun invokeFirst(target: Any, names: List<String>, argSets: List<Array<Any?>>): Any? {
        for (name in names) {
            for (args in argSets) {
                val method = findMethod(target.javaClass, name, args)
                if (method != null) {
                    return try {
                        method.invoke(target, *args)
                    } catch (_: Throwable) {
                        null
                    }
                }
            }
        }
        return null
    }

    private fun findMethod(clazz: Class<*>, name: String, args: Array<Any?>): Method? {
        val methods = clazz.methods
        for (m in methods) {
            if (m.name != name) continue
            if (m.parameterCount != args.size) continue
            val pts = m.parameterTypes
            var ok = true
            for (i in pts.indices) {
                val arg = args[i]
                val pt = pts[i]
                if (arg == null) continue
                if (pt.isPrimitive) {
                    if (pt == java.lang.Long.TYPE && arg is Long) continue
                    if (pt == java.lang.Integer.TYPE && arg is Int) continue
                    if (pt == java.lang.Boolean.TYPE && arg is Boolean) continue
                    if (pt == java.lang.Double.TYPE && arg is Double) continue
                    if (pt == java.lang.Float.TYPE && arg is Float) continue
                    ok = false
                    break
                }
                if (!pt.isAssignableFrom(arg.javaClass)) {
                    ok = false
                    break
                }
            }
            if (ok) return m
        }
        return null
    }

    private inner class ReflectScheduledHandle(private val task: Any?) : ScheduledHandle {
        override fun cancel() {
            val t = task ?: return
            try {
                val m = cancelMethodCache.getOrPut(t.javaClass) {
                    t.javaClass.methods.firstOrNull { it.name == "cancel" && it.parameterCount == 0 }
                        ?: error("cancel() not found")
                }
                m.invoke(t)
            } catch (_: Throwable) {
            }
        }
    }
}
