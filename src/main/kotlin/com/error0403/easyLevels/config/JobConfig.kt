package com.error0403.easyLevels.config

data class JobConfig(
    val id: String,
    val displayName: String,
    val description: String,
    val maxLevel: Int,
    val levels: Map<Int, Long>,
    val expSources: ExpSources,
    val rewards: Map<Int, LevelReward>
)

data class ExpSources(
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

data class LevelReward(
    val commands: List<String> = emptyList(),
    val money: Double = 0.0,
    val points: Int = 0,
    val attributes: Map<String, Double> = emptyMap(),
    val permissions: List<String> = emptyList(),
    val messages: List<String> = emptyList()
)
