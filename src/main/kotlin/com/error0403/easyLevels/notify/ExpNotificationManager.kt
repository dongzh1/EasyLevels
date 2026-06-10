package com.error0403.easyLevels.notify

import com.error0403.easyLevels.EasyLevels
import org.bukkit.Sound
import org.bukkit.entity.Player
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class ExpNotificationManager(private val plugin: EasyLevels) {

    private data class PendingExp(
        val jobs: MutableMap<String, Long> = linkedMapOf(),
        var task: com.error0403.easyLevels.util.ScheduledHandle? = null
    )

    private val pending = ConcurrentHashMap<UUID, PendingExp>()

    fun onExpGain(player: Player, jobDisplayName: String, amount: Long) {
        plugin.langManager.sendActionBar(player, "exp-gain-actionbar", mapOf(
            "{amount}" to amount.toString(),
            "{job}" to jobDisplayName
        ))
        enqueueChatSummary(player, jobDisplayName, amount)
        playExpGainSound(player)
    }

    fun shutdown() {
        for ((uuid, data) in pending) {
            try { data.task?.cancel() } catch (_: Exception) {}
            val player = plugin.server.getPlayer(uuid) ?: continue
            if (player.isOnline && data.jobs.isNotEmpty()) {
                sendChatSummary(player, data.jobs)
            }
        }
        pending.clear()
    }

    fun playLevelUpSound(player: Player) {
        playConfiguredSound(
            player = player,
            enabled = plugin.configManager.levelUpSoundEnabled,
            soundName = plugin.configManager.levelUpSoundType,
            volume = plugin.configManager.levelUpSoundVolume,
            pitch = plugin.configManager.levelUpSoundPitch
        )
    }

    private fun playExpGainSound(player: Player) {
        playConfiguredSound(
            player = player,
            enabled = plugin.configManager.expGainSoundEnabled,
            soundName = plugin.configManager.expGainSoundType,
            volume = plugin.configManager.expGainSoundVolume,
            pitch = plugin.configManager.expGainSoundPitch
        )
    }

    private fun enqueueChatSummary(player: Player, jobDisplayName: String, amount: Long) {
        if (!plugin.configManager.showExpMessage) return

        val uuid = player.uniqueId
        val data = pending.compute(uuid) { _, existing ->
            val next = existing ?: PendingExp()
            next.jobs[jobDisplayName] = (next.jobs[jobDisplayName] ?: 0L) + amount
            next
        } ?: return

        if (data.task != null) return

        val delay = plugin.configManager.expMessageAggregateSeconds.coerceAtLeast(1) * 20L
        data.task = plugin.scheduler.runOnPlayerLater(player, delay, Runnable {
            val current = pending.remove(uuid) ?: return@Runnable
            if (player.isOnline && current.jobs.isNotEmpty()) {
                sendChatSummary(player, current.jobs)
            }
        })
    }

    private fun sendChatSummary(player: Player, jobs: Map<String, Long>) {
        for ((job, total) in jobs) {
            plugin.langManager.sendMessage(player, "exp-gain", mapOf(
                "{amount}" to total.toString(),
                "{job}" to job
            ))
        }
    }

    private fun playConfiguredSound(player: Player, enabled: Boolean, soundName: String, volume: Float, pitch: Float) {
        if (!enabled || !player.isOnline) return

        val sound = try {
            Sound.valueOf(soundName.uppercase())
        } catch (_: IllegalArgumentException) {
            plugin.logger.warning("无效音效配置: $soundName")
            return
        }

        player.playSound(player.location, sound, volume, pitch)
    }
}
