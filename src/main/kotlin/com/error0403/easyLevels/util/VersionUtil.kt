package com.error0403.easyLevels.util

import org.bukkit.Bukkit
import org.bukkit.attribute.Attribute
import org.bukkit.attribute.AttributeInstance
import org.bukkit.attribute.AttributeModifier
import org.bukkit.entity.LivingEntity
import java.nio.charset.StandardCharsets
import java.util.UUID

object VersionUtil {

    private val VERSION_PATTERN = Regex("""(\d+)\.(\d+)(?:\.(\d+))?""")
    private const val ATTRIBUTE_MODIFIER_PREFIX = "easylevels:"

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

    /**
     * 使用可识别的 AttributeModifier 设置 EasyLevels 的属性增量。
     * 先移除同属性旧 modifier，再添加新值，避免跨服/重进服重复叠加 baseValue。
     */
    fun setPluginAttribute(entity: LivingEntity, attributeName: String, amount: Double) {
        try {
            val attribute = Attribute.valueOf(attributeName)
            val instance = entity.getAttribute(attribute) ?: return
            removePluginModifiers(instance, attributeName)
            if (amount == 0.0) return
            instance.addModifier(AttributeModifier(
                pluginModifierUuid(attributeName),
                pluginModifierName(attributeName),
                amount,
                AttributeModifier.Operation.ADD_NUMBER
            ))
        } catch (e: IllegalArgumentException) {
            Bukkit.getLogger().warning("[EasyLevels] 未知属性: $attributeName，此服务端版本可能不支持")
        } catch (e: Exception) {
            Bukkit.getLogger().warning("[EasyLevels] 设置属性 $attributeName 失败: ${e.message}")
        }
    }

    fun clearPluginAttribute(entity: LivingEntity, attributeName: String) {
        try {
            val attribute = Attribute.valueOf(attributeName)
            val instance = entity.getAttribute(attribute) ?: return
            removePluginModifiers(instance, attributeName)
        } catch (e: IllegalArgumentException) {
            Bukkit.getLogger().warning("[EasyLevels] 未知属性: $attributeName，此服务端版本可能不支持")
        } catch (e: Exception) {
            Bukkit.getLogger().warning("[EasyLevels] 清理属性 $attributeName 失败: ${e.message}")
        }
    }

    fun clearAllPluginAttributes(entity: LivingEntity) {
        for (attribute in Attribute.values()) {
            val instance = entity.getAttribute(attribute) ?: continue
            removeEasyLevelsModifiers(instance)
        }
    }

    private fun removePluginModifiers(instance: AttributeInstance, attributeName: String) {
        val uuid = pluginModifierUuid(attributeName)
        val name = pluginModifierName(attributeName)
        for (modifier in instance.modifiers.toList()) {
            if (modifier.uniqueId == uuid || modifier.name == name) {
                instance.removeModifier(modifier)
            }
        }
    }

    private fun removeEasyLevelsModifiers(instance: AttributeInstance) {
        for (modifier in instance.modifiers.toList()) {
            if (modifier.name.startsWith(ATTRIBUTE_MODIFIER_PREFIX)) {
                instance.removeModifier(modifier)
            }
        }
    }

    private fun pluginModifierUuid(attributeName: String): UUID {
        val key = "EasyLevels:${attributeName.uppercase()}"
        return UUID.nameUUIDFromBytes(key.toByteArray(StandardCharsets.UTF_8))
    }

    private fun pluginModifierName(attributeName: String): String {
        return ATTRIBUTE_MODIFIER_PREFIX + attributeName.lowercase()
    }
}
