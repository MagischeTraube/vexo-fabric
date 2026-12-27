package xyz.vexo.features.impl.chat.filter

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import xyz.vexo.Vexo
import xyz.vexo.Vexo.mc
import xyz.vexo.features.impl.chat.ChatScroll
import xyz.vexo.mixin.ChatComponentAccessor
import xyz.vexo.utils.logError
import xyz.vexo.utils.modClickableMessage
import xyz.vexo.utils.modMessage
import xyz.vexo.utils.removeFormatting
import java.io.File

object CustomFilterRules {
    class Rule(val pattern: MessagePattern, val replacement: String?)

    private const val REPLACE_SEPARATOR = " -> "

    private val file = File(Vexo.configDir, "chatfilter_rules.json")
    private val rules: MutableList<Rule> by lazy { load() }

    fun hideOrReplace(message: String): Boolean {
        for (rule in rules) {
            val placeholders = rule.pattern.placeholders(message) ?: continue
            rule.replacement?.let { modMessage(MessageTemplate.formatChatMessage(it, placeholders), prefix = "") }
            return true
        }
        return false
    }

    fun hideSimilar(message: String) {
        val rule = Rule(MessagePattern.similarTo(message), null)
        rules += rule
        save()
        if (!ChatFilter.enabled) ChatFilter.toggle()
        removeFromChat(rule.pattern)
        modClickableMessage("§aHiding messages like this from now on. §7[Click to undo]", "/vexo filter remove ${rules.size}")
    }

    fun addHide(text: String) {
        add(Rule(MessagePattern(text), null))
    }

    fun addReplace(input: String) {
        val text = input.substringBefore(REPLACE_SEPARATOR, missingDelimiterValue = "")
        val replacement = input.substringAfter(REPLACE_SEPARATOR, missingDelimiterValue = "")
        if (text.isBlank() || replacement.isBlank()) {
            modMessage("§cUsage: /vexo filter replace <message>$REPLACE_SEPARATOR<new message>")
            return
        }
        add(Rule(MessagePattern(text), replacement))
    }

    private fun add(rule: Rule) {
        rules += rule
        save()
        modMessage("§aAdded rule §7#${rules.size}§a.")
        if (!ChatFilter.enabled) modMessage("§eEnable the Chat Filter module for your rules to work.")
    }

    fun remove(number: Int) {
        if (number !in 1..rules.size) {
            modMessage("§cNo rule #$number.")
            return
        }
        val removed = rules.removeAt(number - 1)
        save()
        modMessage("§aRemoved rule: §7${removed.pattern.text}")
    }

    fun test(message: String) {
        val rule = rules.firstOrNull { it.pattern.matches(message) }
        when {
            rule == null -> modMessage("§7No rule matches this message.")
            rule.replacement == null -> modMessage("§7This message would be hidden.")
            else -> modMessage("§7Would become: §r${MessageTemplate.formatChatMessage(rule.replacement, rule.pattern.placeholders(message).orEmpty())}")
        }
    }

    fun printList() {
        if (rules.isEmpty()) {
            modMessage("§7No custom rules yet. Easiest way: §fright-click a chat message §7→ §fHide Similar Messages§7.")
            modMessage("§7Or type:", prefix = "  ")
            modMessage("§f/vexo filter hide You sold * for * coins", prefix = "    ")
            modMessage("§f/vexo filter replace You sold {item} for {price} coins -> &6SOLD &f{item} &7for &e{price}", prefix = "    ")
            modMessage("§f* §7matches anything, §f{name} §7remembers a part for the new message, §f& §7adds colors.", prefix = "  ")
            return
        }
        modMessage("§fYour chat rules §7(click one to remove it):")
        rules.forEachIndexed { index, rule ->
            val action = rule.replacement?.let { "§e→ §r${MessageTemplate.formatChatMessage(it, emptyMap())}" } ?: "§c(hidden)"
            modClickableMessage("§7#${index + 1} §f${rule.pattern.text} $action", "/vexo filter remove ${index + 1}", prefix = "  ")
        }
    }

    private fun removeFromChat(pattern: MessagePattern) {
        val accessor = mc.gui.hud.chat as ChatComponentAccessor
        val all = accessor.vexoAllMessages()
        val matching = all.filter { pattern.matches(it.content().string.removeFormatting()) }
        all.removeAll(matching.toSet())
        matching.forEach { ChatScroll.removeLines(accessor, it) }
    }

    private fun save() {
        try {
            val array = JsonArray()
            rules.forEach { rule ->
                array.add(JsonObject().apply {
                    addProperty("pattern", rule.pattern.text)
                    rule.replacement?.let { addProperty("replacement", it) }
                })
            }
            file.writeText(Vexo.gson.toJson(array))
        } catch (e: Exception) {
            logError(e, this)
        }
    }

    private fun load(): MutableList<Rule> {
        if (!file.exists()) return mutableListOf()
        return try {
            JsonParser.parseString(file.readText()).asJsonArray.map { element ->
                val obj = element.asJsonObject
                Rule(MessagePattern(obj.get("pattern").asString), obj.get("replacement")?.asString)
            }.toMutableList()
        } catch (e: Exception) {
            logError(e, this)
            mutableListOf()
        }
    }
}
