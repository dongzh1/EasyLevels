package com.error0403.easyLevels.reward

import com.error0403.easyLevels.config.ConfigManager
import com.error0403.easyLevels.config.LevelReward
import com.error0403.easyLevels.database.DatabaseManager
import com.error0403.easyLevels.redis.RedisManager
import com.error0403.easyLevels.util.MessageUtil
import com.error0403.easyLevels.util.SchedulerAdapter
import com.error0403.easyLevels.util.VersionUtil
import net.milkbowl.vault.economy.Economy
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.permissions.PermissionAttachment
import org.bukkit.plugin.Plugin
import org.bukkit.plugin.java.JavaPlugin
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.logging.Level

class RewardManager(
    private val plugin: JavaPlugin,
    private val scheduler: SchedulerAdapter,
    private val configManager: ConfigManager,
    private val databaseManager: DatabaseManager,
    private val redisManager: RedisManager
) {

    private var economy: Economy? = null
    private var playerPointsApi: Any? = null
    private val permissionAttachments = ConcurrentHashMap<UUID, PermissionAttachment>()

    /**
     * 由 EasyLevels 注入：当奖励导致属性变化时，立即生成属性 baseValue 快照并同步
     */
    var onAttributesChanged: ((Player) -> Unit)? = null

    fun init() {
        economy = null
        playerPointsApi = null

        if (Bukkit.getPluginManager().getPlugin("Vault") != null) {
            val rsp = Bukkit.getServicesManager().getRegistration(Economy::class.java)
            if (rsp != null) {
                economy = rsp.provider
                plugin.logger.info("已对接 Vault 经济系统")
            }
        }

        if (Bukkit.getPluginManager().getPlugin("PlayerPoints") != null) {
            try {
                val ppPlugin = Bukkit.getPluginManager().getPlugin("PlayerPoints")!!
                val getApiMethod = ppPlugin.javaClass.getMethod("getAPI")
                playerPointsApi = getApiMethod.invoke(ppPlugin)
                plugin.logger.info("已对接 PlayerPoints 点券系统")
            } catch (e: Exception) {
                plugin.logger.log(Level.WARNING, "对接 PlayerPoints 失败", e)
            }
        }
    }

    /**
     * 发放升级奖励
     *
     * 线程语义：
     * - 属性/权限/消息：必须由调用方保证在 runOnPlayer(player) 内执行
     * - 指令：强制切到 runGlobal 执行（Folia 下更安全）
     */
    fun grantReward(player: Player, jobId: String, level: Int, reward: LevelReward) {
        val uuid = player.uniqueId
        val playerName = player.name

        // 执行指令（全局上下文）
        if (reward.commands.isNotEmpty()) {
            scheduler.runGlobal(Runnable {
                for (command in reward.commands) {
                    val cmd = command.replace("%player%", playerName).replace("{level}", level.toString())
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd)
                }
            })
        }

        // 发放金币
        if (reward.money > 0 && economy != null) {
            economy!!.depositPlayer(player, reward.money)
        }

        // 发放点券
        if (reward.points > 0 && playerPointsApi != null) {
            try {
                val giveMethod = playerPointsApi!!.javaClass.getMethod("give", UUID::class.java, Int::class.java)
                giveMethod.invoke(playerPointsApi, uuid, reward.points)
            } catch (e: Exception) {
                plugin.logger.log(Level.WARNING, "发放点券失败", e)
            }
        }

        // 设置属性
        for ((attrName, attrValue) in reward.attributes) {
            VersionUtil.modifyAttribute(player, attrName, attrValue)
        }
        if (reward.attributes.isNotEmpty()) {
            onAttributesChanged?.invoke(player)
        }

        // 授予权限
        if (reward.permissions.isNotEmpty()) {
            val attachment = getOrCreateAttachment(player)
            for (perm in reward.permissions) {
                attachment.setPermission(perm, true)
            }
            player.recalculatePermissions()
        }

        // 发送消息
        for (msg in reward.messages) {
            val formatted = MessageUtil.format(msg, mapOf("{player}" to playerName, "{level}" to level.toString()), player)
            player.sendMessage(formatted)
        }
    }

    /**
     * 撤回指定等级的属性和权限奖励（降级时调用）
     *
     * 权限/属性都不做快照存储：由调用方根据 jobs 配置与等级决定要撤回什么。
     */
    fun revokeReward(player: Player, jobId: String, level: Int, reward: LevelReward) {
        // 撤回属性
        if (reward.attributes.isNotEmpty()) {
            for ((attrName, attrValue) in reward.attributes) {
                VersionUtil.modifyAttribute(player, attrName, -attrValue)
            }
            onAttributesChanged?.invoke(player)
        }

        // 撤回权限
        if (reward.permissions.isNotEmpty()) {
            val attachment = permissionAttachments[player.uniqueId]
            if (attachment != null) {
                for (perm in reward.permissions) {
                    attachment.unsetPermission(perm)
                }
                player.recalculatePermissions()
            }
        }
    }

    fun grantPermissions(player: Player, permissions: Collection<String>) {
        if (permissions.isEmpty()) return
        val attachment = getOrCreateAttachment(player)
        for (perm in permissions) {
            attachment.setPermission(perm, true)
        }
        player.recalculatePermissions()
    }

    fun cleanupPlayer(uuid: UUID) {
        val attachment = permissionAttachments.remove(uuid)
        if (attachment != null) {
            try {
                attachment.remove()
            } catch (_: Exception) {
            }
        }
    }

    private fun getOrCreateAttachment(player: Player): PermissionAttachment {
        return permissionAttachments.getOrPut(player.uniqueId) {
            player.addAttachment(plugin)
        }
    }
}
