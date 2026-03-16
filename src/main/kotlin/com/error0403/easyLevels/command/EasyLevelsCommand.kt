package com.error0403.easyLevels.command

import com.error0403.easyLevels.EasyLevels
import org.bukkit.Bukkit
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter

class EasyLevelsCommand(private val plugin: EasyLevels) : CommandExecutor, TabCompleter {

    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        if (!sender.hasPermission("easylevels.admin")) {
            plugin.langManager.sendMessage(sender, "no-permission")
            return true
        }

        if (args.isEmpty()) {
            plugin.langManager.sendMessage(sender, "command-usage")
            return true
        }

        when (args[0].lowercase()) {
            "reload" -> handleReload(sender)
            "jobs" -> handleJobs(sender, args)
            else -> plugin.langManager.sendMessage(sender, "command-usage")
        }

        return true
    }

    private fun handleReload(sender: CommandSender) {
        plugin.reload()
        plugin.langManager.sendMessage(sender, "reload")
    }

    private fun handleJobs(sender: CommandSender, args: Array<out String>) {
        // /el jobs <职业> <玩家> <exp|level> <add|reduce|set> <数量>
        if (args.size < 6) {
            plugin.langManager.sendMessage(sender, "command-usage")
            return
        }

        val jobId = args[1].lowercase()
        val playerName = args[2]
        val type = args[3].lowercase()
        val action = args[4].lowercase()
        val amountStr = args[5]

        // 验证职业
        val jobConfig = plugin.jobManager.getJob(jobId)
        if (jobConfig == null) {
            plugin.langManager.sendMessage(sender, "job-not-found", mapOf("{job}" to jobId))
            return
        }

        // 验证玩家
        val target = Bukkit.getPlayerExact(playerName)
        if (target == null) {
            plugin.langManager.sendMessage(sender, "player-not-online", mapOf("{player}" to playerName))
            return
        }

        // 验证数量
        val amount = amountStr.toLongOrNull()
        if (amount == null || amount < 0) {
            plugin.langManager.sendMessage(sender, "invalid-number")
            return
        }

        when (type) {
            "exp" -> handleExpCommand(sender, target, jobId, action, amount)
            "level" -> handleLevelCommand(sender, target, jobId, jobConfig, action, amount.toInt())
            else -> plugin.langManager.sendMessage(sender, "command-usage")
        }
    }

    private fun handleExpCommand(sender: CommandSender, target: org.bukkit.entity.Player, jobId: String, action: String, amount: Long) {
        val placeholders = mapOf("{player}" to target.name, "{job}" to jobId, "{amount}" to amount.toString())

        plugin.scheduler.runOnPlayer(target, Runnable {
            if (!target.isOnline) return@Runnable
            when (action) {
                "add" -> plugin.addExp(target, jobId, amount)
                "reduce" -> plugin.reduceExp(target, jobId, amount)
                "set" -> plugin.setExp(target, jobId, amount)
                else -> {
                    plugin.langManager.sendMessage(sender, "command-usage")
                    return@Runnable
                }
            }
        })

        when (action) {
            "add" -> plugin.langManager.sendMessage(sender, "exp-added", placeholders)
            "reduce" -> plugin.langManager.sendMessage(sender, "exp-reduced", placeholders)
            "set" -> plugin.langManager.sendMessage(sender, "exp-set", placeholders)
            else -> plugin.langManager.sendMessage(sender, "command-usage")
        }
    }

    private fun handleLevelCommand(
        sender: CommandSender,
        target: org.bukkit.entity.Player,
        jobId: String,
        jobConfig: com.error0403.easyLevels.config.JobConfig,
        action: String,
        amount: Int
    ) {
        val placeholders = mapOf("{player}" to target.name, "{job}" to jobId, "{amount}" to amount.toString())
        val currentData = plugin.playerDataManager.getPlayerJobData(target.uniqueId, jobId)
        val currentLevel = currentData?.level ?: 1

        plugin.scheduler.runOnPlayer(target, Runnable {
            if (!target.isOnline) return@Runnable

            when (action) {
                "add" -> {
                    val newLevel = minOf(currentLevel + amount, jobConfig.maxLevel)
                    val exp = plugin.jobManager.getExpForLevel(jobConfig, newLevel)
                    plugin.playerDataManager.setLevel(target.uniqueId, jobId, newLevel, exp)
                    for (lvl in (currentLevel + 1)..newLevel) {
                        jobConfig.rewards[lvl]?.let { reward ->
                            plugin.rewardManager.grantReward(target, jobId, lvl, reward)
                        }
                    }
                }

                "reduce" -> {
                    val newLevel = maxOf(1, currentLevel - amount)
                    val exp = plugin.jobManager.getExpForLevel(jobConfig, newLevel)
                    plugin.playerDataManager.setLevel(target.uniqueId, jobId, newLevel, exp)
                    for (lvl in (newLevel + 1)..currentLevel) {
                        jobConfig.rewards[lvl]?.let { reward ->
                            plugin.rewardManager.revokeReward(target, jobId, lvl, reward)
                        }
                    }
                }

                "set" -> {
                    val newLevel = maxOf(1, minOf(amount, jobConfig.maxLevel))
                    val exp = plugin.jobManager.getExpForLevel(jobConfig, newLevel)
                    plugin.playerDataManager.setLevel(target.uniqueId, jobId, newLevel, exp)
                    if (newLevel > currentLevel) {
                        for (lvl in (currentLevel + 1)..newLevel) {
                            jobConfig.rewards[lvl]?.let { reward ->
                                plugin.rewardManager.grantReward(target, jobId, lvl, reward)
                            }
                        }
                    } else if (newLevel < currentLevel) {
                        for (lvl in (newLevel + 1)..currentLevel) {
                            jobConfig.rewards[lvl]?.let { reward ->
                                plugin.rewardManager.revokeReward(target, jobId, lvl, reward)
                            }
                        }
                    }
                }

                else -> {
                    plugin.langManager.sendMessage(sender, "command-usage")
                    return@Runnable
                }
            }

            // 命令修改等级后也要落库（保持与 addExp 路径一致）
            val finalData = plugin.playerDataManager.getPlayerJobData(target.uniqueId, jobId) ?: return@Runnable
            plugin.persistJobUpdateAsync(target.uniqueId, jobId, finalData.level, finalData.exp)
        })

        when (action) {
            "add" -> plugin.langManager.sendMessage(sender, "level-added", placeholders)
            "reduce" -> plugin.langManager.sendMessage(sender, "level-reduced", placeholders)
            "set" -> plugin.langManager.sendMessage(sender, "level-set", placeholders)
            else -> plugin.langManager.sendMessage(sender, "command-usage")
        }
    }

    override fun onTabComplete(sender: CommandSender, command: Command, alias: String, args: Array<out String>): List<String>? {
        if (!sender.hasPermission("easylevels.admin")) return emptyList()

        return when (args.size) {
            1 -> listOf("jobs", "reload").filter { it.startsWith(args[0], ignoreCase = true) }
            2 -> if (args[0].equals("jobs", ignoreCase = true)) {
                plugin.jobManager.getJobIds().filter { it.startsWith(args[1], ignoreCase = true) }.toList()
            } else emptyList()

            3 -> if (args[0].equals("jobs", ignoreCase = true)) {
                Bukkit.getOnlinePlayers().map { it.name }.filter { it.startsWith(args[2], ignoreCase = true) }
            } else emptyList()

            4 -> if (args[0].equals("jobs", ignoreCase = true)) {
                listOf("exp", "level").filter { it.startsWith(args[3], ignoreCase = true) }
            } else emptyList()

            5 -> if (args[0].equals("jobs", ignoreCase = true)) {
                listOf("add", "reduce", "set").filter { it.startsWith(args[4], ignoreCase = true) }
            } else emptyList()

            6 -> if (args[0].equals("jobs", ignoreCase = true)) {
                listOf("1", "10", "100", "1000")
            } else emptyList()

            else -> emptyList()
        }
    }
}
