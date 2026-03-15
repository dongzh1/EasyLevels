package com.error0403.easyLevels.util

import org.bukkit.Bukkit
import org.bukkit.attribute.Attribute
import org.bukkit.entity.LivingEntity

object VersionUtil {

    private val VERSION_PATTERN = Regex("""(\d+)\.(\d+)(?:\.(\d+))?""")

    val serverVersion: IntArray by lazy {
        val versionStr = Bukkit.getBukkitVersion()
        val match = VERSION_PATTERN.find(versionStr)
        if (match != null) {
            intArrayOf(
                match.groupValues[1].toIntOrNull() ?: 1,
                match.groupValues[2].toIntOrNull() ?: 18,
                match.groupValues[3].toIntOrNull() ?: 0
            )
        } else {
            intArrayOf(1, 18, 0)
        }
    }

    val major get() = serverVersion[0]
    val minor get() = serverVersion[1]

    fun isAtLeast(major: Int, minor: Int): Boolean {
        return this.major > major || (this.major == major && this.minor >= minor)
    }

    /**
     * 安全修改实体属性值
     * 兼容 1.18-1.21+ 所有版本，使用 Attribute.valueOf 动态获取
     */
    fun modifyAttribute(entity: LivingEntity, attributeName: String, amount: Double) {
        try {
            val attribute = Attribute.valueOf(attributeName)
            val instance = entity.getAttribute(attribute) ?: return
            instance.baseValue += amount
        } catch (e: IllegalArgumentException) {
            Bukkit.getLogger().warning("[EasyLevels] 未知属性: $attributeName，此服务端版本可能不支持")
        } catch (e: Exception) {
            Bukkit.getLogger().warning("[EasyLevels] 设置属性 $attributeName 失败: ${e.message}")
        }
    }
}
