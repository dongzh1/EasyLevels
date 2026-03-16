package com.error0403.easyLevels.listener

import com.error0403.easyLevels.EasyLevels
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent

class PlayerListener(private val plugin: EasyLevels) : Listener {

    @EventHandler(priority = EventPriority.MONITOR)
    fun onPlayerJoin(event: PlayerJoinEvent) {
        plugin.loadPlayerOnJoin(event.player)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onPlayerQuit(event: PlayerQuitEvent) {
        val player = event.player
        val uuid = player.uniqueId

        plugin.savePlayerData(uuid)

        // Folia 下权限附件/实体相关操作必须在实体线程
        plugin.scheduler.runOnPlayer(player, Runnable {
            plugin.rewardManager.cleanupPlayer(uuid)
        })

        plugin.playerDataManager.removePlayer(uuid)
    }
}
