package com.error0403.easyLevels.util

import org.bukkit.Bukkit
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

object MessageUtil {

    private var papiEnabled = false

    fun init() {
        papiEnabled = Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null
    }

    /**
     * 统一的消息格式化方法
     * 1. 替换插件内部变量 {xxx}
     * 2. 解析 PAPI 变量 %xxx%（如果玩家在线且 PAPI 可用）
     * 3. 颜色码转换（& 颜色码 + HEX）
     */
    fun format(message: String, placeholders: Map<String, String> = emptyMap(), player: Player? = null): String {
        var result = message
        // 替换插件内部变量
        for ((key, value) in placeholders) {
            result = result.replace(key, value)
        }
        // 解析 PAPI 变量
        if (papiEnabled && player != null) {
            try {
                result = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, result)
            } catch (e: Exception) {
                Bukkit.getLogger().warning("[EasyLevels] PAPI 变量解析失败: ${e.message}")
            }
        }
        // 颜色码转换
        return ColorUtil.colorize(result)
    }

    /**
     * 格式化并发送消息
     */
    fun send(sender: CommandSender, message: String, placeholders: Map<String, String> = emptyMap()) {
        val player = sender as? Player
        sender.sendMessage(format(message, placeholders, player))
    }
}
