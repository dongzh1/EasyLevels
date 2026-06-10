package com.error0403.easyLevels.util

import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks
import net.momirealms.craftengine.bukkit.api.CraftEngineItems
import org.bukkit.Bukkit
import org.bukkit.block.Block
import org.bukkit.inventory.ItemStack

object CraftEngineHook {

    val isEnabled: Boolean by lazy {
        Bukkit.getPluginManager().getPlugin("CraftEngine") != null
    }

    fun getBlockId(block: Block): String? {
        if (!isEnabled) return null
        return try {
            val state = CraftEngineBlocks.getCustomBlockState(block) ?: return null
            state.owner().value().id().asString()
        } catch (_: Exception) {
            null
        }
    }

    fun getItemId(itemStack: ItemStack): String? {
        if (!isEnabled) return null
        return try {
            CraftEngineItems.getCustomItemId(itemStack)?.asString()
        } catch (_: Exception) {
            null
        }
    }
}
