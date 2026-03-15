package com.error0403.easyLevels.job

import java.util.*
import java.util.concurrent.ConcurrentHashMap

class PlayerDataManager {

    // uuid -> (jobId -> PlayerJobData)
    private val cache = ConcurrentHashMap<UUID, ConcurrentHashMap<String, PlayerJobData>>()

    fun getPlayerJobs(uuid: UUID): Map<String, PlayerJobData> {
        return cache[uuid] ?: emptyMap()
    }

    fun getPlayerJobData(uuid: UUID, jobId: String): PlayerJobData? {
        return cache[uuid]?.get(jobId)
    }

    fun setPlayerJobData(uuid: UUID, jobId: String, level: Int, exp: Long) {
        cache.getOrPut(uuid) { ConcurrentHashMap() }[jobId] = PlayerJobData(level, exp, dirty = false)
    }

    fun addExp(uuid: UUID, jobId: String, amount: Long): PlayerJobData {
        val jobs = cache.getOrPut(uuid) { ConcurrentHashMap() }
        val current = jobs.getOrPut(jobId) { PlayerJobData(1, 0) }
        val updated = current.copy(exp = current.exp + amount, dirty = true)
        jobs[jobId] = updated
        return updated
    }

    fun setExp(uuid: UUID, jobId: String, exp: Long): PlayerJobData {
        val jobs = cache.getOrPut(uuid) { ConcurrentHashMap() }
        val current = jobs.getOrPut(jobId) { PlayerJobData(1, 0) }
        val updated = current.copy(exp = maxOf(0, exp), dirty = true)
        jobs[jobId] = updated
        return updated
    }

    fun setLevel(uuid: UUID, jobId: String, level: Int, exp: Long): PlayerJobData {
        val jobs = cache.getOrPut(uuid) { ConcurrentHashMap() }
        val updated = PlayerJobData(maxOf(1, level), maxOf(0, exp), dirty = true)
        jobs[jobId] = updated
        return updated
    }

    fun getDirtyData(): Map<UUID, Map<String, PlayerJobData>> {
        val dirty = mutableMapOf<UUID, MutableMap<String, PlayerJobData>>()
        for ((uuid, jobs) in cache) {
            for ((jobId, data) in jobs) {
                if (data.dirty) {
                    dirty.getOrPut(uuid) { mutableMapOf() }[jobId] = data
                }
            }
        }
        return dirty
    }

    fun markClean(uuid: UUID, jobId: String) {
        cache[uuid]?.computeIfPresent(jobId) { _, data -> data.copy(dirty = false) }
    }

    fun removePlayer(uuid: UUID) {
        cache.remove(uuid)
    }

    fun getAllCachedPlayers(): Set<UUID> = cache.keys.toSet()
}

data class PlayerJobData(
    val level: Int = 1,
    val exp: Long = 0,
    val dirty: Boolean = true
)
