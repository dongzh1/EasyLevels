package com.error0403.easyLevels.config

data class JobConfig(
    val id: String,
    val displayName: String,
    val description: String,
    val maxLevel: Int,
    val levels: Map<Int, Long>,
    val expSources: ExpSources,
    val weapon: WeaponConfig,
    val rewards: Map<Int, LevelReward>
)

data class ExpSources(
    val custom: Map<String, Int> = emptyMap(),
    val breakBlock: Map<String, Int> = emptyMap(),
    val placeBlock: Map<String, Int> = emptyMap(),
    val killEntity: Map<String, Int> = emptyMap(),
    val feedAnimal: Map<String, Int> = emptyMap(),
    val fish: Map<String, Int> = emptyMap(),
    val craft: Map<String, Int> = emptyMap(),
    val enchant: Map<String, Int> = emptyMap(),
    val brew: Map<String, Int> = emptyMap(),
    val smelt: Map<String, Int> = emptyMap(),
    val trade: Map<String, Int> = emptyMap(),
    val shear: Map<String, Int> = emptyMap(),
    val milk: Map<String, Int> = emptyMap()
)

data class WeaponConfig(
    val enabled: Boolean = false,
    val weapons: Set<String> = emptySet(),
    val exp: WeaponExpConfig = WeaponExpConfig(),
    val damage: WeaponDamageConfig = WeaponDamageConfig(),
    val recursionGuardTicks: Int = 20,
    val mythicSkills: Map<String, WeaponMythicSkillConfig> = emptyMap()
)

data class WeaponExpConfig(
    val enabled: Boolean = false,
    val perFinalDamage: Double = 0.0,
    val minExp: Int = 1,
    val maxExpPerHit: Int = 16,
    val sameTargetCooldownMs: Long = 700L,
    val playerTargetMultiplier: Double = 0.2
)

data class WeaponDamageConfig(
    val enabled: Boolean = false,
    val baseBonus: Double = 0.0,
    val bonusPerLevel: Double = 0.0,
    val maxBonus: Double = 0.0
)

data class WeaponMythicSkillConfig(
    val enabled: Boolean = false,
    val skill: String = "",
    val minLevel: Int = 1,
    val chance: Double = 0.0,
    val cooldownSeconds: Int = 0,
    val power: Double = 1.0
)

data class LevelReward(
    val commands: List<String> = emptyList(),
    val money: Double = 0.0,
    val points: Int = 0,
    val attributes: Map<String, Double> = emptyMap(),
    val permissions: List<String> = emptyList(),
    val messages: List<String> = emptyList()
)
