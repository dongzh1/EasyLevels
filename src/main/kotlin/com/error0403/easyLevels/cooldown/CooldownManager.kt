package com.error0403.easyLevels.cooldown

import com.error0403.easyLevels.config.ConfigManager
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class CooldownManager(private val configManager: ConfigManager) {

    // 击杀冷却: "attacker_uuid:victim_uuid" -> 过期时间戳
    private val killCooldowns = ConcurrentHashMap<String, Long>()

    // 方块冷却: "player_uuid:x:y:z:world:material" -> 过期时间戳
    private val blockCooldowns = ConcurrentHashMap<String, Long>()

    // 通用行为冷却: "action:key" -> 过期时间戳
    private val actionCooldowns = ConcurrentHashMap<String, Long>()

    /**
     * 检查击杀同一玩家是否在冷却中
     * @return true 表示在冷却中（不应获得经验）
     */
    fun isKillOnCooldown(attackerUUID: UUID, victimUUID: UUID): Boolean {
        val key = "${attackerUUID}:${victimUUID}"
        val expiry = killCooldowns[key] ?: return false
        if (System.currentTimeMillis() > expiry) {
            killCooldowns.remove(key)
            return false
        }
        return true
    }

    fun setKillCooldown(attackerUUID: UUID, victimUUID: UUID) {
        val key = "${attackerUUID}:${victimUUID}"
        killCooldowns[key] = System.currentTimeMillis() + (configManager.cooldownKillSamePlayerSeconds * 1000L)
    }

    /**
     * 检查同一位置同种方块是否在冷却中
     * @return true 表示在冷却中（不应获得经验）
     */
    fun isBlockOnCooldown(playerUUID: UUID, world: String, x: Int, y: Int, z: Int, material: String): Boolean {
        val key = "${playerUUID}:${x}:${y}:${z}:${world}:${material}"
        val expiry = blockCooldowns[key] ?: return false
        if (System.currentTimeMillis() > expiry) {
            blockCooldowns.remove(key)
            return false
        }
        return true
    }

    fun setBlockCooldown(playerUUID: UUID, world: String, x: Int, y: Int, z: Int, material: String) {
        val key = "${playerUUID}:${x}:${y}:${z}:${world}:${material}"
        blockCooldowns[key] = System.currentTimeMillis() + (configManager.cooldownBreakSameBlockSeconds * 1000L)
    }

    /**
     * 通用行为冷却：action+自定义key（比如 playerUUID / cowUUID / 位置等）
     *
     * @return true 表示可以获得经验（并写入冷却）；false 表示冷却中
     */
    fun tryAction(action: String, key: String, seconds: Int): Boolean {
        if (seconds <= 0) return true
        val now = System.currentTimeMillis()
        val mapKey = "${action}:${key}"
        val expiry = actionCooldowns[mapKey]
        if (expiry != null && expiry > now) return false
        actionCooldowns[mapKey] = now + seconds * 1000L
        return true
    }

    /**
     * 清理过期的冷却记录
     */
    fun cleanup() {
        val now = System.currentTimeMillis()
        killCooldowns.entries.removeIf { it.value < now }
        blockCooldowns.entries.removeIf { it.value < now }
        actionCooldowns.entries.removeIf { it.value < now }
    }
}
