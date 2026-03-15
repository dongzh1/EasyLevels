package com.error0403.easyLevels.redis

import com.error0403.easyLevels.config.ConfigManager
import org.bukkit.plugin.java.JavaPlugin
import redis.clients.jedis.JedisPool
import redis.clients.jedis.JedisPoolConfig
import java.util.UUID
import java.util.logging.Level

class RedisManager(private val plugin: JavaPlugin, private val configManager: ConfigManager) {

    private var pool: JedisPool? = null
    private val prefix get() = configManager.redisKeyPrefix

    val isEnabled get() = pool != null

    fun init(): Boolean {
        if (!configManager.redisEnabled) return false
        return try {
            val poolConfig = JedisPoolConfig().apply {
                maxTotal = 16
                maxIdle = 8
                minIdle = 2
                testOnBorrow = true
            }
            val password = configManager.redisPassword.ifEmpty { null }
            pool = JedisPool(
                poolConfig,
                configManager.redisHost,
                configManager.redisPort,
                3000,
                password,
                configManager.redisDatabase
            )
            pool!!.resource.use { it.ping() }
            plugin.logger.info("Redis 连接成功")
            true
        } catch (e: Exception) {
            plugin.logger.log(Level.SEVERE, "Redis 连接失败", e)
            pool = null
            false
        }
    }

    // ==================== Key 构造 ====================

    private fun jobsKey(uuid: UUID) = "${prefix}player:${uuid}:jobs"
    private fun attrsKey(uuid: UUID) = "${prefix}player:${uuid}:attrs"

    private fun ttlSeconds(): Long = (configManager.redisTtlMinutes.toLong() * 60L).coerceAtLeast(60L)

    // ==================== jobs (Hash) ====================

    /**
     * Hash: field=jobId, value="level|exp"
     */
    fun cacheJob(uuid: UUID, jobId: String, level: Int, exp: Long) {
        if (!isEnabled) return
        try {
            pool!!.resource.use { jedis ->
                val key = jobsKey(uuid)
                jedis.hset(key, jobId, "${level}|${exp}")
                jedis.expire(key, ttlSeconds())
            }
        } catch (e: Exception) {
            plugin.logger.log(Level.WARNING, "Redis 写入 jobs 失败", e)
        }
    }

    fun cacheJobs(uuid: UUID, jobs: Map<String, Pair<Int, Long>>) {
        if (!isEnabled) return
        if (jobs.isEmpty()) return
        try {
            pool!!.resource.use { jedis ->
                val key = jobsKey(uuid)
                val map = jobs.mapValues { (jobId, pair) -> "${pair.first}|${pair.second}" }
                jedis.hset(key, map)
                jedis.expire(key, ttlSeconds())
            }
        } catch (e: Exception) {
            plugin.logger.log(Level.WARNING, "Redis 写入 jobs 失败", e)
        }
    }

    fun getCachedJobs(uuid: UUID): Map<String, Pair<Int, Long>> {
        if (!isEnabled) return emptyMap()
        return try {
            pool!!.resource.use { jedis ->
                val data = jedis.hgetAll(jobsKey(uuid))
                if (data.isEmpty()) return emptyMap()
                val result = mutableMapOf<String, Pair<Int, Long>>()
                for ((jobId, raw) in data) {
                    val parts = raw.split('|', limit = 2)
                    if (parts.size != 2) continue
                    val level = parts[0].toIntOrNull() ?: continue
                    val exp = parts[1].toLongOrNull() ?: continue
                    result[jobId] = Pair(level, exp)
                }
                result
            }
        } catch (e: Exception) {
            plugin.logger.log(Level.WARNING, "Redis 读取 jobs 失败", e)
            emptyMap()
        }
    }

    // ==================== attrs (String JSON) ====================

    fun cacheAttrsJson(uuid: UUID, json: String) {
        if (!isEnabled) return
        try {
            pool!!.resource.use { jedis ->
                val key = attrsKey(uuid)
                jedis.set(key, json)
                jedis.expire(key, ttlSeconds())
            }
        } catch (e: Exception) {
            plugin.logger.log(Level.WARNING, "Redis 写入 attrs 失败", e)
        }
    }

    fun getCachedAttrsJson(uuid: UUID): String? {
        if (!isEnabled) return null
        return try {
            pool!!.resource.use { jedis ->
                jedis.get(attrsKey(uuid))
            }
        } catch (e: Exception) {
            plugin.logger.log(Level.WARNING, "Redis 读取 attrs 失败", e)
            null
        }
    }

    // ==================== TTL 续期 ====================

    fun renewPlayerTtl(uuid: UUID) {
        if (!isEnabled) return
        try {
            pool!!.resource.use { jedis ->
                val ttl = ttlSeconds()
                jedis.expire(jobsKey(uuid), ttl)
                jedis.expire(attrsKey(uuid), ttl)
            }
        } catch (e: Exception) {
            plugin.logger.log(Level.WARNING, "Redis 续期 TTL 失败", e)
        }
    }

    fun close() {
        try {
            pool?.close()
        } catch (_: Exception) {
        }
    }
}
