package com.error0403.easyLevels.menu

import com.error0403.easyLevels.EasyLevels
import com.error0403.easyLevels.config.JobConfig
import com.error0403.easyLevels.config.LevelReward
import com.error0403.easyLevels.util.MessageUtil
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.ItemMeta
import java.io.File
import kotlin.math.ceil
import kotlin.math.roundToInt

class MenuManager(private val plugin: EasyLevels) : Listener {

    private lateinit var mainConfig: YamlConfiguration
    private lateinit var detailConfig: YamlConfiguration
    private val actions = mutableMapOf<Inventory, Map<Int, List<String>>>()

    fun load() {
        val menuDir = File(plugin.dataFolder, "menus")
        if (!menuDir.exists()) menuDir.mkdirs()
        ensureResource("menus/main.yml")
        ensureResource("menus/detail.yml")
        mainConfig = YamlConfiguration.loadConfiguration(File(menuDir, "main.yml"))
        detailConfig = YamlConfiguration.loadConfiguration(File(menuDir, "detail.yml"))
    }

    private fun ensureResource(path: String) {
        val file = File(plugin.dataFolder, path)
        if (file.exists()) return
        try {
            plugin.saveResource(path, false)
        } catch (_: IllegalArgumentException) {
            file.parentFile?.mkdirs()
        }
    }

    fun openMain(player: Player) {
        val layout = mainConfig.getStringList("layout").takeIf { it.isNotEmpty() } ?: listOf("#########", "#JJJJJJJ#", "#########")
        val inv = Bukkit.createInventory(player, layout.size * 9, color(replace(mainConfig.getString("title", "&6职业等级")!!, player)))
        val slotActions = mutableMapOf<Int, List<String>>()
        val jobs = plugin.jobManager.getAllJobs().values.sortedBy { it.id }
        val contentChar = mainConfig.getString("jobs.char", "J")!!.firstOrNull() ?: 'J'
        var jobIndex = 0
        fillStaticItems(inv, layout, mainConfig.getConfigurationSection("items"), emptyMap(), player, slotActions)
        layout.forEachIndexed { row, line ->
            line.forEachIndexed { col, char ->
                if (char != contentChar) return@forEachIndexed
                val job = jobs.getOrNull(jobIndex++) ?: return@forEachIndexed
                val placeholders = jobPlaceholders(player, job)
                val section = mainConfig.getConfigurationSection("jobs.item") ?: return@forEachIndexed
                val slot = row * 9 + col
                inv.setItem(slot, item(section, placeholders, player))
                slotActions[slot] = section.getStringList("left")
            }
        }
        actions[inv] = slotActions
        player.openInventory(inv)
    }

    fun openJob(player: Player, jobId: String, page: Int = 1) {
        val job = plugin.jobManager.getJob(jobId) ?: return
        val layout = detailConfig.getStringList("layout").takeIf { it.isNotEmpty() } ?: listOf("#########", "#LLLLLLL#", "P###B###N")
        val levelSlots = layout.sumOf { line -> line.count { it == (detailConfig.getString("levels.char", "L")!!.firstOrNull() ?: 'L') } }
            .coerceAtLeast(1)
        val totalPages = ceil(job.maxLevel.toDouble() / levelSlots.toDouble()).toInt().coerceAtLeast(1)
        val currentPage = page.coerceIn(1, totalPages)
        val base = jobPlaceholders(player, job) + mapOf(
            "{page}" to currentPage.toString(),
            "{total_pages}" to totalPages.toString(),
            "{previous_page}" to (currentPage - 1).coerceAtLeast(1).toString(),
            "{next_page}" to (currentPage + 1).coerceAtMost(totalPages).toString()
        )
        val inv = Bukkit.createInventory(player, layout.size * 9, color(replace(detailConfig.getString("title", "&6{job}")!!, player, base)))
        val slotActions = mutableMapOf<Int, List<String>>()
        fillStaticItems(inv, layout, detailConfig.getConfigurationSection("items"), base, player, slotActions)
        fillButtons(inv, layout, base, player, slotActions, currentPage, totalPages)

        val contentChar = detailConfig.getString("levels.char", "L")!!.firstOrNull() ?: 'L'
        var level = (currentPage - 1) * levelSlots + 1
        layout.forEachIndexed { row, line ->
            line.forEachIndexed { col, char ->
                if (char != contentChar || level > job.maxLevel) return@forEachIndexed
                val placeholders = base + levelPlaceholders(player, job, level)
                val state = levelState(player, job, level)
                val section = detailConfig.getConfigurationSection("levels.$state") ?: return@forEachIndexed
                inv.setItem(row * 9 + col, item(section, placeholders, player))
                level++
            }
        }
        actions[inv] = slotActions
        player.openInventory(inv)
    }

    private fun fillStaticItems(
        inv: Inventory,
        layout: List<String>,
        items: ConfigurationSection?,
        placeholders: Map<String, String>,
        player: Player,
        slotActions: MutableMap<Int, List<String>>
    ) {
        if (items == null) return
        layout.forEachIndexed { row, line ->
            line.forEachIndexed { col, char ->
                val section = items.getConfigurationSection(char.toString()) ?: return@forEachIndexed
                val slot = row * 9 + col
                inv.setItem(slot, item(section, placeholders, player))
                slotActions[slot] = section.getStringList("left")
            }
        }
    }

    private fun fillButtons(
        inv: Inventory,
        layout: List<String>,
        placeholders: Map<String, String>,
        player: Player,
        slotActions: MutableMap<Int, List<String>>,
        page: Int,
        totalPages: Int
    ) {
        val buttons = mapOf('P' to "previous-page", 'N' to "next-page", 'B' to "back", 'C' to "close")
        layout.forEachIndexed { row, line ->
            line.forEachIndexed { col, char ->
                val id = buttons[char] ?: return@forEachIndexed
                val raw = detailConfig.getConfigurationSection("buttons.$id") ?: return@forEachIndexed
                val section = when (id) {
                    "previous-page" -> raw.getConfigurationSection(if (page > 1) "meet" else "deny") ?: raw
                    "next-page" -> raw.getConfigurationSection(if (page < totalPages) "meet" else "deny") ?: raw
                    else -> raw
                }
                val slot = row * 9 + col
                inv.setItem(slot, item(section, placeholders, player))
                slotActions[slot] = section.getStringList("left")
            }
        }
    }

    @EventHandler
    fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        val slotActions = actions[event.inventory] ?: return
        event.isCancelled = true
        val commands = slotActions[event.rawSlot] ?: return
        for (command in commands) {
            runAction(player, command)
        }
    }

    private fun runAction(player: Player, raw: String) {
        val text = color(raw).trim()
        when {
            text.equals("[close]", ignoreCase = true) -> player.closeInventory()
            text.startsWith("[menu]", ignoreCase = true) -> {
                val args = text.substringAfter("]").trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                when (args.getOrNull(0)?.lowercase()) {
                    "main" -> openMain(player)
                    "job" -> openJob(player, args.getOrNull(1) ?: return, args.getOrNull(2)?.toIntOrNull() ?: 1)
                }
            }
        }
    }

    private fun item(section: ConfigurationSection, placeholders: Map<String, String>, player: Player): ItemStack {
        val material = Material.matchMaterial(section.getString("item", "STONE") ?: "STONE") ?: Material.STONE
        val stack = ItemStack(material)
        val meta = stack.itemMeta
        if (meta != null) {
            meta.setDisplayName(color(replace(section.getString("name", material.name) ?: material.name, player, placeholders)))
            val lore = mutableListOf<String>()
            for (line in section.getStringList("lore")) {
                if (line == "{reward_lore}") {
                    lore += placeholders["{reward_lore}"]?.split("\n").orEmpty()
                } else {
                    lore += color(replace(line, player, placeholders))
                }
            }
            meta.lore = lore
            section.getInt("custom_model_data", 0).takeIf { it > 0 }?.let { meta.setCustomModelData(it) }
            stack.itemMeta = meta
        }
        return stack
    }

    private fun jobPlaceholders(player: Player, job: JobConfig): Map<String, String> {
        val data = plugin.playerDataManager.getPlayerJobData(player.uniqueId, job.id)
        val level = data?.level ?: 1
        val exp = data?.exp ?: 0L
        val next = plugin.jobManager.getNextLevelExp(job, level)
        val previous = plugin.jobManager.getExpForLevel(job, level)
        val remaining = if (next == Long.MAX_VALUE) 0 else (next - exp).coerceAtLeast(0)
        val progress = if (next == Long.MAX_VALUE) 1.0 else ((exp - previous).toDouble() / (next - previous).coerceAtLeast(1)).coerceIn(0.0, 1.0)
        return mapOf(
            "{job}" to job.displayName,
            "{job_id}" to job.id,
            "{job_description}" to job.description,
            "{player_level}" to level.toString(),
            "{max_level}" to job.maxLevel.toString(),
            "{player_exp}" to exp.toString(),
            "{next_exp}" to if (next == Long.MAX_VALUE) "MAX" else next.toString(),
            "{remaining_exp}" to remaining.toString(),
            "{progress}" to "${(progress * 100.0).roundToInt()}%",
            "{progress_bar}" to progressBar(progress)
        )
    }

    private fun levelPlaceholders(player: Player, job: JobConfig, level: Int): Map<String, String> {
        val data = plugin.playerDataManager.getPlayerJobData(player.uniqueId, job.id)
        val exp = data?.exp ?: 0L
        val required = plugin.jobManager.getExpForLevel(job, level)
        val remaining = (required - exp).coerceAtLeast(0)
        val progress = if (required <= 0L) 1.0 else (exp.toDouble() / required.toDouble()).coerceIn(0.0, 1.0)
        return mapOf(
            "{level}" to level.toString(),
            "{required_exp}" to required.toString(),
            "{remaining_exp}" to remaining.toString(),
            "{level_status}" to levelState(player, job, level),
            "{level_progress}" to "${(progress * 100.0).roundToInt()}%",
            "{reward_lore}" to rewardLore(job.rewards[level])
        )
    }

    private fun levelState(player: Player, job: JobConfig, level: Int): String {
        val current = plugin.playerDataManager.getPlayerJobData(player.uniqueId, job.id)?.level ?: 1
        return when {
            level < current -> "achieved"
            level == current -> "current"
            else -> "locked"
        }
    }

    private fun rewardLore(reward: LevelReward?): String {
        if (reward == null) return color("&7无额外奖励")
        val lines = mutableListOf<String>()
        if (reward.money > 0.0) lines += color("&8- &e金币: &f${reward.money}")
        if (reward.points > 0) lines += color("&8- &b点券: &f${reward.points}")
        reward.commands.forEach { lines += color("&8- &7命令: &f$it") }
        reward.permissions.forEach { lines += color("&8- &a权限: &f$it") }
        reward.attributes.forEach { (key, value) -> lines += color("&8- &d属性: &f$key +$value") }
        reward.messages.forEach { lines += color("&8- &7提示: &f$it") }
        return (if (lines.isEmpty()) listOf(color("&7无额外奖励")) else listOf(color("&6奖励:")) + lines).joinToString("\n")
    }

    private fun progressBar(progress: Double): String {
        val filled = (progress * 10).roundToInt().coerceIn(0, 10)
        return "&a" + "|".repeat(filled) + "&7" + "|".repeat(10 - filled)
    }

    private fun replace(text: String, player: Player, placeholders: Map<String, String> = emptyMap()): String {
        return MessageUtil.applyPlaceholders(text, placeholders, player)
    }

    private fun color(text: String): String {
        return text.replace('&', '§')
    }
}
