package com.error0403.easyLevels.placeholder

import com.error0403.easyLevels.EasyLevels
import me.clip.placeholderapi.expansion.PlaceholderExpansion
import org.bukkit.entity.Player

class EasyLevelsExpansion(private val plugin: EasyLevels) : PlaceholderExpansion() {

    override fun getIdentifier(): String = "easylevels"

    override fun getAuthor(): String = "error0403"

    override fun getVersion(): String = plugin.description.version

    override fun persist(): Boolean = true

    override fun canRegister(): Boolean = true

    override fun onPlaceholderRequest(player: Player?, params: String): String? {
        if (player == null) return null

        // %easylevels_jobs_number% - 已加入的职业数量
        if (params.equals("jobs_number", ignoreCase = true)) {
            val count = plugin.jobManager.getJobIds().count { jobId ->
                player.hasPermission("easylevels.jobs.$jobId")
            }
            return count.toString()
        }

        // %easylevels_jobs_<职业名>_level% - 职业等级
        // %easylevels_jobs_<职业名>_exp% - 职业经验
        // %easylevels_jobs_<职业名>_nextexp% - 距离下一级的经验
        if (params.startsWith("jobs_", ignoreCase = true)) {
            val parts = params.substring(5) // 去掉 "jobs_"
            val lastUnderscore = parts.lastIndexOf('_')
            if (lastUnderscore == -1) return null

            val jobId = parts.substring(0, lastUnderscore).lowercase()
            val type = parts.substring(lastUnderscore + 1).lowercase()

            val jobConfig = plugin.jobManager.getJob(jobId) ?: return null
            val playerData = plugin.playerDataManager.getPlayerJobData(player.uniqueId, jobId)
            val level = playerData?.level ?: 1
            val exp = playerData?.exp ?: 0L

            return when (type) {
                "level" -> level.toString()
                "exp" -> exp.toString()
                "nextexp" -> {
                    val nextLevelExp = plugin.jobManager.getNextLevelExp(jobConfig, level)
                    if (nextLevelExp == Long.MAX_VALUE) "MAX"
                    else (nextLevelExp - exp).coerceAtLeast(0).toString()
                }
                else -> null
            }
        }

        return null
    }
}
