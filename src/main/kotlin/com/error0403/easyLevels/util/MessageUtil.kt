package com.error0403.easyLevels.util

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

object MessageUtil {

    private var papiEnabled = false
    private val miniMessage = MiniMessage.miniMessage()

    fun init() {
        papiEnabled = Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null
    }

    /**
     * 统一的变量替换方法
     * 1. 替换插件内部变量 {xxx}
     * 2. 解析 PAPI 变量 %xxx%（如果玩家在线且 PAPI 可用）
     */
    fun applyPlaceholders(message: String, placeholders: Map<String, String> = emptyMap(), player: Player? = null): String {
        var result = message
        for ((key, value) in placeholders) {
            result = result.replace(key, value)
        }
        if (papiEnabled && player != null) {
            try {
                result = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, result)
            } catch (e: Exception) {
                Bukkit.getLogger().warning("[EasyLevels] PAPI 变量解析失败: ${e.message}")
            }
        }
        return result
    }

    /**
     * 统一的消息格式化方法
     * 1. 替换插件内部变量 {xxx}
     * 2. 解析 PAPI 变量 %xxx%（如果玩家在线且 PAPI 可用）
     * 3. MiniMessage 反序列化为 Component
     */
    fun format(message: String, placeholders: Map<String, String> = emptyMap(), player: Player? = null): Component {
        val result = applyPlaceholders(message, placeholders, player)
        return miniMessage.deserialize(result)
    }

    /**
     * 格式化为纯文本（用于日志等场景）
     */
    fun formatPlain(message: String, placeholders: Map<String, String> = emptyMap(), player: Player? = null): String {
        val component = format(message, placeholders, player)
        return PlainTextComponentSerializer.plainText().serialize(component)
    }

    /**
     * 格式化并发送消息
     */
    fun send(sender: CommandSender, message: String, placeholders: Map<String, String> = emptyMap()) {
        val player = sender as? Player
        sender.sendMessage(format(message, placeholders, player))
    }
}
