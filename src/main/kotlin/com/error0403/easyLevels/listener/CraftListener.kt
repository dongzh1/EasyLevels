package com.error0403.easyLevels.listener

import com.error0403.easyLevels.EasyLevels
import com.error0403.easyLevels.util.CraftEngineHook
import org.bukkit.Bukkit
import org.bukkit.block.BrewingStand
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.enchantment.EnchantItemEvent
import org.bukkit.event.inventory.BrewEvent
import org.bukkit.event.inventory.CraftItemEvent
import org.bukkit.event.inventory.FurnaceExtractEvent
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class CraftListener(private val plugin: EasyLevels) : Listener {

    // 酿造台追踪: "world:x:y:z" -> 操作过该酿造台的玩家UUID集合
    private val brewingStandUsers = ConcurrentHashMap<String, MutableSet<UUID>>()

    private fun brewingKey(worldName: String, x: Int, y: Int, z: Int): String =
        "$worldName:$x:$y:$z"

    // ==================== 酿造台追踪 ====================

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onBrewingInteract(event: InventoryClickEvent) {
        val holder = event.inventory.holder ?: return
        if (holder !is BrewingStand) return
        val player = event.whoClicked as? Player ?: return
        val key = brewingKey(holder.world.name, holder.x, holder.y, holder.z)
        brewingStandUsers.getOrPut(key) { ConcurrentHashMap.newKeySet() }.add(player.uniqueId)
    }

    @EventHandler
    fun onBrewingStandClose(event: InventoryCloseEvent) {
        val holder = event.inventory.holder ?: return
        if (holder !is BrewingStand) return
        val key = brewingKey(holder.world.name, holder.x, holder.y, holder.z)
        val set = brewingStandUsers[key] ?: return
        set.remove(event.player.uniqueId)
        if (set.isEmpty()) {
            brewingStandUsers.remove(key)
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onBrewingStandBreak(event: BlockBreakEvent) {
        if (event.block.state is BrewingStand) {
            val b = event.block
            brewingStandUsers.remove(brewingKey(b.world.name, b.x, b.y, b.z))
        }
    }

    // ==================== 合成 ====================

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onCraft(event: CraftItemEvent) {
        val player = event.whoClicked as? Player ?: return
        val resultItem = event.recipe.result
        val customId = CraftEngineHook.getItemId(resultItem)
        val materialName = resultItem.type.name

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
            val exp = (if (customId != null) jobConfig.expSources.craft[customId] else null)
                ?: jobConfig.expSources.craft[materialName]
                ?: jobConfig.expSources.craft["ANY"]
                ?: continue
            plugin.addExp(player, jobId, exp.toLong())
        }
    }

    // ==================== 附魔 ====================

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onEnchant(event: EnchantItemEvent) {
        val player = event.enchanter
        val customId = CraftEngineHook.getItemId(event.item)
        val materialName = event.item.type.name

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
            val exp = (if (customId != null) jobConfig.expSources.enchant[customId] else null)
                ?: jobConfig.expSources.enchant[materialName]
                ?: jobConfig.expSources.enchant["ANY"]
                ?: continue
            plugin.addExp(player, jobId, exp.toLong())
        }
    }

    // ==================== 酿造 ====================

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

        // 只给追踪到操作过此酿造台的玩家发放经验
        val key = brewingKey(block.world.name, block.x, block.y, block.z)
        val playerUuids = brewingStandUsers[key] ?: return
        if (playerUuids.isEmpty()) return

        for (uuid in playerUuids.toList()) {
            val player = Bukkit.getPlayer(uuid) ?: continue
            if (!player.isOnline) continue

            val jobs = plugin.jobManager.getAllJobs()
            for ((jobId, jobConfig) in jobs) {
                if (!player.hasPermission("easylevels.jobs.$jobId")) continue
                val exp = jobConfig.expSources.brew["ANY"] ?: continue
                plugin.addExp(player, jobId, exp.toLong())
            }
        }
    }

    // ==================== 熔炼 ====================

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
