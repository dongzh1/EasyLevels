package com.error0403.easyLevels.listener

import com.error0403.easyLevels.EasyLevels
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.enchantment.EnchantItemEvent
import org.bukkit.event.inventory.BrewEvent
import org.bukkit.event.inventory.CraftItemEvent
import org.bukkit.event.inventory.FurnaceExtractEvent

class CraftListener(private val plugin: EasyLevels) : Listener {

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onCraft(event: CraftItemEvent) {
        val player = event.whoClicked as? Player ?: return
        val resultMaterial = event.recipe.result.type.name

        if (plugin.configManager.cooldownCraftEnabled) {
            val ok = plugin.cooldownManager.tryAction(
                action = "craft",
                key = player.uniqueId.toString(),
                seconds = plugin.configManager.cooldownCraftSeconds
            )
            if (!ok) return
        }

        val jobs = plugin.jobManager.getAllJobs()
        for ((jobId, jobConfig) in jobs) {
            if (!player.hasPermission("easylevels.jobs.$jobId")) continue
            val exp = jobConfig.expSources.craft[resultMaterial]
                ?: jobConfig.expSources.craft["ANY"]
                ?: continue
            plugin.addExp(player, jobId, exp.toLong())
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onEnchant(event: EnchantItemEvent) {
        val player = event.enchanter
        val itemMaterial = event.item.type.name

        if (plugin.configManager.cooldownEnchantEnabled) {
            val ok = plugin.cooldownManager.tryAction(
                action = "enchant",
                key = player.uniqueId.toString(),
                seconds = plugin.configManager.cooldownEnchantSeconds
            )
            if (!ok) return
        }

        val jobs = plugin.jobManager.getAllJobs()
        for ((jobId, jobConfig) in jobs) {
            if (!player.hasPermission("easylevels.jobs.$jobId")) continue
            val exp = jobConfig.expSources.enchant[itemMaterial]
                ?: jobConfig.expSources.enchant["ANY"]
                ?: continue
            plugin.addExp(player, jobId, exp.toLong())
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onBrew(event: BrewEvent) {
        val block = event.block

        if (plugin.configManager.cooldownBrewEnabled) {
            val ok = plugin.cooldownManager.tryAction(
                action = "brew",
                key = "${block.world.name}:${block.x}:${block.y}:${block.z}",
                seconds = plugin.configManager.cooldownBrewSeconds
            )
            if (!ok) return
        }

        // BrewEvent 没有直接的玩家引用，需要通过 BrewingStand 获取
        // 给 BrewingStand 周围的玩家发放经验
        val nearbyPlayers = block.world.players.filter {
            it.location.distanceSquared(block.location) <= 100 // 10格内
        }

        for (player in nearbyPlayers) {
            val jobs = plugin.jobManager.getAllJobs()
            for ((jobId, jobConfig) in jobs) {
                if (!player.hasPermission("easylevels.jobs.$jobId")) continue
                val exp = jobConfig.expSources.brew["ANY"] ?: continue
                plugin.addExp(player, jobId, exp.toLong())
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onFurnaceExtract(event: FurnaceExtractEvent) {
        val player = event.player
        val resultMaterial = event.itemType.name

        if (plugin.configManager.cooldownSmeltEnabled) {
            val ok = plugin.cooldownManager.tryAction(
                action = "smelt",
                key = player.uniqueId.toString(),
                seconds = plugin.configManager.cooldownSmeltSeconds
            )
            if (!ok) return
        }

        val jobs = plugin.jobManager.getAllJobs()
        for ((jobId, jobConfig) in jobs) {
            if (!player.hasPermission("easylevels.jobs.$jobId")) continue
            val exp = jobConfig.expSources.smelt[resultMaterial]
                ?: jobConfig.expSources.smelt["ANY"]
                ?: continue
            // 按取出的数量计算经验
            plugin.addExp(player, jobId, exp.toLong() * event.itemAmount)
        }
    }
}
