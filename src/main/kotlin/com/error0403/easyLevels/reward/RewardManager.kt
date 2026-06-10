package com.error0403.easyLevels.reward

import com.error0403.easyLevels.config.ConfigManager
import com.error0403.easyLevels.config.LevelReward
import com.error0403.easyLevels.database.DatabaseManager
import com.error0403.easyLevels.redis.RedisManager
import com.error0403.easyLevels.util.MessageUtil
import com.error0403.easyLevels.util.SchedulerAdapter
import net.milkbowl.vault.economy.Economy
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.permissions.PermissionAttachment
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
     * - 权限/消息：必须由调用方保证在 runOnPlayer(player) 内执行
     * - 属性是状态型奖励，由 EasyLevels.refreshPlayerState 统一重算，避免重复叠加
     * - 指令：强制切到 runGlobal 执行（Folia 下更安全）
     */
    fun grantReward(player: Player, jobId: String, level: Int, reward: LevelReward) {
        val uuid = player.uniqueId
        val playerName = player.name

        // 执行指令（全局上下文）
        if (reward.commands.isNotEmpty()) {
            scheduler.runGlobal(Runnable {
                val placeholders = mapOf(
                    "%player%" to playerName,
                    "{player}" to playerName,
                    "{level}" to level.toString()
                )
                for (command in reward.commands) {
                    val cmd = MessageUtil.applyPlaceholders(command, placeholders, player)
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
            val component = MessageUtil.format(msg, mapOf("{player}" to playerName, "{level}" to level.toString()), player)
            player.sendMessage(component)
        }
    }

    /**
     * 撤回指定等级的权限奖励（降级时调用）
     *
     * 属性由 EasyLevels.refreshPlayerState 统一重算，不在这里增减。
     */
    fun revokeReward(player: Player, jobId: String, level: Int, reward: LevelReward) {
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
