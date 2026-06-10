package com.error0403.easyLevels.listener

import com.error0403.easyLevels.EasyLevels
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToLong
import kotlin.random.Random

class WeaponListener(private val plugin: EasyLevels) : Listener {

    private val hitCooldowns = ConcurrentHashMap<String, Long>()
    private val skillCooldowns = ConcurrentHashMap<String, Long>()

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onDamage(event: EntityDamageByEntityEvent) {
        val player = event.damager as? Player ?: return
        val target = event.entity as? LivingEntity ?: return
        val weaponType = player.inventory.itemInMainHand.type.name
        val jobs = plugin.jobManager.getAllJobs()
        for ((jobId, job) in jobs) {
            val weapon = job.weapon
            if (!weapon.enabled || weapon.weapons.isEmpty() || weaponType !in weapon.weapons) continue
            if (!player.hasPermission("easylevels.jobs.$jobId")) continue
            val data = plugin.playerDataManager.getPlayerJobData(player.uniqueId, jobId)
            val level = data?.level ?: 1

            if (weapon.damage.enabled) {
                val bonus = (weapon.damage.baseBonus + weapon.damage.bonusPerLevel * level)
                    .coerceAtMost(weapon.damage.maxBonus)
                    .coerceAtLeast(0.0)
                if (bonus > 0.0) {
                    event.damage = event.damage * (1.0 + bonus)
                }
            }

            if (weapon.exp.enabled) {
                val key = "${jobId}:${player.uniqueId}:${target.uniqueId}"
                val now = System.currentTimeMillis()
                val until = hitCooldowns[key]
                if (until == null || until <= now) {
                    hitCooldowns[key] = now + weapon.exp.sameTargetCooldownMs
                    val multiplier = if (target is Player) weapon.exp.playerTargetMultiplier else 1.0
                    val amount = (event.finalDamage * weapon.exp.perFinalDamage * multiplier)
                        .roundToLong()
                        .coerceAtLeast(weapon.exp.minExp.toLong())
                        .coerceAtMost(weapon.exp.maxExpPerHit.toLong())
                    if (amount > 0) plugin.addExp(player, jobId, amount)
                }
            }

            triggerSkills(player, target, jobId, level)
        }
    }

    private fun triggerSkills(player: Player, target: LivingEntity, jobId: String, level: Int) {
        val job = plugin.jobManager.getJob(jobId) ?: return
        if (job.weapon.mythicSkills.isEmpty()) return
        if (plugin.server.pluginManager.getPlugin("MythicMobs") == null) return
        for ((skillId, skill) in job.weapon.mythicSkills) {
            if (!skill.enabled || skill.skill.isBlank() || level < skill.minLevel) continue
            if (Random.nextDouble() > skill.chance.coerceIn(0.0, 1.0)) continue
            val key = "${jobId}:${skillId}:${player.uniqueId}"
            val now = System.currentTimeMillis()
            val until = skillCooldowns[key]
            if (until != null && until > now) continue
            skillCooldowns[key] = now + skill.cooldownSeconds * 1000L
            if (!castMythicSkill(player, target, skill.skill, skill.power)) {
                plugin.logger.warning("触发 MythicMobs 技能失败: ${skill.skill}")
            }
        }
    }

    private fun castMythicSkill(player: Player, target: LivingEntity, skillName: String, power: Double): Boolean {
        return runCatching {
            val clazz = Class.forName("io.lumine.mythic.bukkit.MythicBukkit")
            val inst = clazz.getMethod("inst").invoke(null)
            val apiHelper = inst.javaClass.getMethod("getAPIHelper").invoke(inst)
            val methods = apiHelper.javaClass.methods.filter { it.name == "castSkill" }
            for (method in methods) {
                val types = method.parameterTypes
                val args = when (types.size) {
                    3 -> arrayOf(player, skillName, target)
                    4 -> arrayOf(player, skillName, target, power)
                    else -> null
                } ?: continue
                runCatching {
                    method.invoke(apiHelper, *args)
                    return true
                }
            }
            false
        }.getOrDefault(false)
    }
}
