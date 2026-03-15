package com.error0403.easyLevels.config

import com.error0403.easyLevels.util.MessageUtil
import org.bukkit.command.CommandSender
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin
import java.io.File

class LangManager(
    private val plugin: JavaPlugin,
    private val configManager: ConfigManager
) {

    private lateinit var langConfig: YamlConfiguration
    private var prefix = ""

    fun load() {
        val requestedCode = configManager.language
        val langDir = File(plugin.dataFolder, "lang")
        if (!langDir.exists()) {
            langDir.mkdirs()
        }

        val effectiveCode = ensureLangFile(langDir, requestedCode)
        val langFile = File(langDir, "$effectiveCode.yml")

        langConfig = YamlConfiguration.loadConfiguration(langFile)
        prefix = langConfig.getString("prefix", "&7[&aEasyLevels&7] ")!!
    }

    private fun ensureLangFile(langDir: File, code: String): String {
        val targetFile = File(langDir, "$code.yml")
        if (targetFile.exists()) return code

        // 从 jar 释放 resources/lang/<code>.yml
        try {
            plugin.saveResource("lang/$code.yml", false)
        } catch (_: IllegalArgumentException) {
            plugin.logger.warning("Unknown language '$code', fallback to 'en'")
            return ensureLangFile(langDir, "en")
        }

        return if (targetFile.exists()) code else run {
            // 理论上 saveResource 会创建文件；这里兜底回退
            plugin.logger.warning("Failed to extract lang file '$code.yml', fallback to 'en'")
            ensureLangFile(langDir, "en")
        }
    }

    fun getRawMessage(key: String): String {
        return langConfig.getString(key, "&cMissing message: $key")!!
    }

    fun getMessage(key: String, placeholders: Map<String, String> = emptyMap(), player: Player? = null): String {
        val raw = getRawMessage(key)
        val withPrefix = placeholders + ("{prefix}" to prefix)
        return MessageUtil.format(raw, withPrefix, player)
    }

    fun sendMessage(sender: CommandSender, key: String, placeholders: Map<String, String> = emptyMap()) {
        val player = sender as? Player
        sender.sendMessage(getMessage(key, placeholders, player))
    }
}
