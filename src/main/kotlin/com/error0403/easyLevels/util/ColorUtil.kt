package com.error0403.easyLevels.util

import org.bukkit.ChatColor
import java.util.regex.Pattern

object ColorUtil {

    private val HEX_PATTERN = Pattern.compile("&#([0-9a-fA-F]{6})")

    fun colorize(message: String): String {
        var result = message
        // 处理 HEX 颜色（1.16+）
        val matcher = HEX_PATTERN.matcher(result)
        val buffer = StringBuffer()
        while (matcher.find()) {
            val hex = matcher.group(1)
            val replacement = buildHexColor(hex)
            matcher.appendReplacement(buffer, replacement)
        }
        matcher.appendTail(buffer)
        result = buffer.toString()
        // 处理 & 颜色码
        return ChatColor.translateAlternateColorCodes('&', result)
    }

    private fun buildHexColor(hex: String): String {
        val sb = StringBuilder("\u00a7x")
        for (c in hex) {
            sb.append("\u00a7").append(c)
        }
        return sb.toString()
    }
}
