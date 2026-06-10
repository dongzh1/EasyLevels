package com.error0403.easyLevels.listener

import com.error0403.easyLevels.EasyLevels
import com.error0403.easyLevels.util.CraftEngineHook
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.block.BlockPlaceEvent

class BlockListener(private val plugin: EasyLevels) : Listener {

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onBlockBreak(event: BlockBreakEvent) {
        val player = event.player
        val block = event.block
        val customId = CraftEngineHook.getBlockId(block)
        val materialName = block.type.name

        // 检查方块冷却（可开关）
        val cooldownKey = customId ?: materialName
        if (plugin.configManager.cooldownBreakSameBlockEnabled) {
            if (plugin.cooldownManager.isBlockOnCooldown(
                    player.uniqueId,
                    block.world.name,
                    block.x, block.y, block.z,
                    cooldownKey
                )
            ) return
        }

        val jobs = plugin.jobManager.getAllJobs()
        for ((jobId, jobConfig) in jobs) {
            if (!player.hasPermission("easylevels.jobs.$jobId")) continue
            val exp = (if (customId != null) jobConfig.expSources.breakBlock[customId] else null)
                ?: jobConfig.expSources.breakBlock[materialName]
                ?: continue

            if (plugin.configManager.cooldownBreakSameBlockEnabled) {
                plugin.cooldownManager.setBlockCooldown(
                    player.uniqueId,
                    block.world.name,
                    block.x, block.y, block.z,
                    cooldownKey
                )
            }
            plugin.addExp(player, jobId, exp.toLong())
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onBlockPlace(event: BlockPlaceEvent) {
        val player = event.player
        val block = event.block
        val customId = CraftEngineHook.getBlockId(block)
        val materialName = block.type.name
        val cooldownKey = customId ?: materialName

        // 放置方块冷却（可选）：默认关闭
        if (plugin.configManager.cooldownPlaceBlockEnabled) {
            val ok = plugin.cooldownManager.tryAction(
                action = "place-block",
                key = "${player.uniqueId}:${block.world.name}:${block.x}:${block.y}:${block.z}:${cooldownKey}",
                seconds = plugin.configManager.cooldownPlaceBlockSeconds
            )
            if (!ok) return
        }

        val jobs = plugin.jobManager.getAllJobs()
        for ((jobId, jobConfig) in jobs) {
            if (!player.hasPermission("easylevels.jobs.$jobId")) continue
            val exp = (if (customId != null) jobConfig.expSources.placeBlock[customId] else null)
                ?: jobConfig.expSources.placeBlock[materialName]
                ?: continue
            plugin.addExp(player, jobId, exp.toLong())
        }
    }
}
