package com.error0403.easyLevels.listener

import com.error0403.easyLevels.EasyLevels
import org.bukkit.block.Container
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerInteractEvent

class ExplorerListener(private val plugin: EasyLevels) : Listener {

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onInteract(event: PlayerInteractEvent) {
        val player = event.player
        val block = event.clickedBlock ?: return
        val state = block.state
        if (state is Container) {
            if (plugin.configManager.cooldownExplorerContainerEnabled) {
                val ok = plugin.cooldownManager.tryAction(
                    action = "explorer-container",
                    key = "${player.uniqueId}:${block.world.name}:${block.x}:${block.y}:${block.z}:${block.type.name}",
                    seconds = plugin.configManager.cooldownExplorerContainerSeconds
                )
                if (!ok) return
            }
            plugin.grantCustomExp(player, "explorer.container.${block.type.name}")
            plugin.grantCustomExp(player, "explorer.container.any")
            return
        }

        if (block.type.name == "TRIAL_SPAWNER") {
            if (plugin.configManager.cooldownExplorerTrialSpawnerEnabled) {
                val ok = plugin.cooldownManager.tryAction(
                    action = "explorer-trial-spawner",
                    key = "${player.uniqueId}:${block.world.name}:${block.x}:${block.y}:${block.z}",
                    seconds = plugin.configManager.cooldownExplorerTrialSpawnerSeconds
                )
                if (!ok) return
            }
            plugin.grantCustomExp(player, "explorer.trial_spawner")
        }
    }
}
