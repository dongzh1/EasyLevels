package com.error0403.easyLevels.listener

import com.error0403.easyLevels.EasyLevels
import com.error0403.easyLevels.util.CraftEngineHook
import org.bukkit.entity.AbstractVillager
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryType
import org.bukkit.inventory.MerchantInventory

class TradeListener(private val plugin: EasyLevels) : Listener {

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onVillagerTrade(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        val inv = event.inventory

        // 检查是否是村民交易界面且点击了结果槽位
        if (inv !is MerchantInventory) return
        if (event.slotType != InventoryType.SlotType.RESULT) return

        // 确保结果槽位有物品且玩家光标没有物品（真正取出）
        val currentItem = event.currentItem ?: return
        if (currentItem.type.isAir) return
        if (event.cursor != null && !event.cursor!!.type.isAir) {
            // 光标有物品时只能 shift 点击
            if (!event.isShiftClick) return
        }

        if (plugin.configManager.cooldownTradeEnabled) {
            val merchantUuid = (inv.merchant as? AbstractVillager)?.uniqueId?.toString() ?: "unknown"
            val ok = plugin.cooldownManager.tryAction(
                action = "trade",
                key = "${player.uniqueId}:${merchantUuid}",
                seconds = plugin.configManager.cooldownTradeSeconds
            )
            if (!ok) return
        }

        val resultMaterial = currentItem.type.name
        val customId = CraftEngineHook.getItemId(currentItem)

        val jobs = plugin.jobManager.getAllJobs()
        for ((jobId, jobConfig) in jobs) {
            if (!player.hasPermission("easylevels.jobs.$jobId")) continue
            val exp = (if (customId != null) jobConfig.expSources.trade[customId] else null)
                ?: jobConfig.expSources.trade[resultMaterial]
                ?: jobConfig.expSources.trade["ANY"]
                ?: continue
            plugin.addExp(player, jobId, exp.toLong())
        }
    }
}
