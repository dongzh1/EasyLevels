package com.error0403.easyLevels.listener

import com.error0403.easyLevels.EasyLevels
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityBreedEvent
import org.bukkit.event.entity.EntityDeathEvent
import org.bukkit.event.player.PlayerBucketFillEvent
import org.bukkit.event.player.PlayerShearEntityEvent

class EntityListener(private val plugin: EasyLevels) : Listener {

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onEntityKill(event: EntityDeathEvent) {
        val killer = event.entity.killer ?: return
        val entityType = event.entity.type.name

        // 击杀玩家的冷却检查
        if (event.entity is Player) {
            if (!plugin.configManager.cooldownKillSamePlayerEnabled) {
                // 关闭"击杀同玩家冷却"时仍正常给经验
            } else {
                val victim = event.entity as Player
                if (plugin.cooldownManager.isKillOnCooldown(killer.uniqueId, victim.uniqueId)) return
                plugin.cooldownManager.setKillCooldown(killer.uniqueId, victim.uniqueId)
            }
        }

        val jobs = plugin.jobManager.getAllJobs()
        for ((jobId, jobConfig) in jobs) {
            if (!killer.hasPermission("easylevels.jobs.$jobId")) continue
            val exp = jobConfig.expSources.killEntity[entityType] ?: continue
            plugin.addExp(killer, jobId, exp.toLong())
        }
    }

    /**
     * 使用 EntityBreedEvent 精确检测喂养繁殖
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onEntityBreed(event: EntityBreedEvent) {
        val breeder = event.breeder as? Player ?: return
        val entityType = event.entity.type.name

        if (plugin.configManager.cooldownBreedEnabled) {
            val ok = plugin.cooldownManager.tryAction(
                action = "breed",
                key = breeder.uniqueId.toString(),
                seconds = plugin.configManager.cooldownBreedSeconds
            )
            if (!ok) return
        }

        val jobs = plugin.jobManager.getAllJobs()
        for ((jobId, jobConfig) in jobs) {
            if (!breeder.hasPermission("easylevels.jobs.$jobId")) continue
            val exp = jobConfig.expSources.feedAnimal[entityType] ?: continue
            plugin.addExp(breeder, jobId, exp.toLong())
        }
    }

    /**
     * 挤牛奶检测：使用 PlayerBucketFillEvent
     * 只有桶真正被填满时才触发，比 PlayerInteractEntityEvent 更可靠
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onBucketFill(event: PlayerBucketFillEvent) {
        if (event.bucket != Material.MILK_BUCKET) return
        val player = event.player

        if (plugin.configManager.cooldownMilkEnabled) {
            val ok = plugin.cooldownManager.tryAction(
                action = "milk",
                key = player.uniqueId.toString(),
                seconds = plugin.configManager.cooldownMilkSeconds
            )
            if (!ok) return
        }

        val jobs = plugin.jobManager.getAllJobs()
        for ((jobId, jobConfig) in jobs) {
            if (!player.hasPermission("easylevels.jobs.$jobId")) continue
            val exp = jobConfig.expSources.milk["COW"]
                ?: jobConfig.expSources.milk["ANY"]
                ?: continue
            plugin.addExp(player, jobId, exp.toLong())
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onPlayerShear(event: PlayerShearEntityEvent) {
        val player = event.player
        val entityType = event.entity.type.name

        if (plugin.configManager.cooldownShearEnabled) {
            val ok = plugin.cooldownManager.tryAction(
                action = "shear",
                key = "${player.uniqueId}:${event.entity.uniqueId}",
                seconds = plugin.configManager.cooldownShearSeconds
            )
            if (!ok) return
        }

        val jobs = plugin.jobManager.getAllJobs()
        for ((jobId, jobConfig) in jobs) {
            if (!player.hasPermission("easylevels.jobs.$jobId")) continue
            val exp = jobConfig.expSources.shear[entityType] ?: continue
            plugin.addExp(player, jobId, exp.toLong())
        }
    }
}
