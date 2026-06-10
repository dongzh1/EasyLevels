package com.error0403.easyLevels.listener

import com.error0403.easyLevels.EasyLevels
import com.error0403.easyLevels.util.CraftEngineHook
import org.bukkit.entity.Item
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerFishEvent

class FishListener(private val plugin: EasyLevels) : Listener {

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onFish(event: PlayerFishEvent) {
        if (event.state != PlayerFishEvent.State.CAUGHT_FISH) return

        val player = event.player
        val caught = event.caught as? Item ?: return
        val itemStack = caught.itemStack
        val materialName = itemStack.type.name
        val customId = CraftEngineHook.getItemId(itemStack)

        if (plugin.configManager.cooldownFishEnabled) {
            val ok = plugin.cooldownManager.tryAction(
                action = "fish",
                key = player.uniqueId.toString(),
                seconds = plugin.configManager.cooldownFishSeconds
            )
            if (!ok) return
        }

        val jobs = plugin.jobManager.getAllJobs()
        for ((jobId, jobConfig) in jobs) {
            if (!player.hasPermission("easylevels.jobs.$jobId")) continue
            val exp = (if (customId != null) jobConfig.expSources.fish[customId] else null)
                ?: jobConfig.expSources.fish[materialName]
                ?: jobConfig.expSources.fish["ANY"]
                ?: continue
            plugin.addExp(player, jobId, exp.toLong())
        }
    }
}
