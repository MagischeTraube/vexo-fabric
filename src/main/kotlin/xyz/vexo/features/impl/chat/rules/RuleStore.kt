package xyz.vexo.features.impl.chat.rules

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import xyz.vexo.Vexo
import xyz.vexo.features.impl.chat.filter.MessagePattern
import xyz.vexo.features.impl.chat.filter.MessageTemplate
import xyz.vexo.utils.logError
import java.io.File

/** A rule made from a built-in message keeps that message's [builtInRegex]; [text] then only describes it. */
class FilterRule(
    text: String,
    var replacement: String? = null,
    var enabled: Boolean = true,
    val builtInRegex: String? = null
) {
    private val regex = builtInRegex?.let(::Regex)

    var pattern = MessagePattern(text)
        private set

    var text: String
        get() = pattern.text
        set(value) {
            pattern = MessagePattern(value)
        }

    val isValid get() = regex != null || pattern.hasFixedText

    fun matches(message: String) = regex?.containsMatchIn(message) ?: (isValid && pattern.matches(message))

    fun copy() = FilterRule(text, replacement, enabled, builtInRegex)

    /** The message to show instead, or null if the matching message is just hidden. */
    fun replacementFor(message: String): String? {
        val template = replacement?.takeIf { it.isNotBlank() } ?: return null
        val placeholders = if (regex != null) mapOf("message" to message) else pattern.placeholders(message).orEmpty()
        return MessageTemplate.formatChatMessage(template, placeholders)
    }
}

object RuleStore {
    private val file = File(Vexo.configDir, "chatfilter_rules.json")
    private val stored: MutableList<FilterRule> by lazy { load() }

    val rules: List<FilterRule> get() = stored

    fun firstMatch(message: String) = stored.firstOrNull { it.enabled && it.matches(message) }

    fun add(rule: FilterRule) {
        stored += rule
        save()
    }

    fun apply(draft: FilterRule, rule: FilterRule) {
        if (!draft.isValid) return
        rule.text = draft.text
        rule.replacement = draft.replacement
        if (rule !in stored) stored += rule
        save()
    }

    fun remove(rule: FilterRule) {
        stored -= rule
        rule.builtInRegex?.let { BuiltInRules.setOff(Regex(it), false) }
        save()
    }

    fun save() {
        try {
            val array = JsonArray()
            stored.forEach { rule ->
                array.add(JsonObject().apply {
                    addProperty("pattern", rule.text)
                    rule.replacement?.let { addProperty("replacement", it) }
                    addProperty("enabled", rule.enabled)
                    rule.builtInRegex?.let { addProperty("regex", it) }
                })
            }
            file.writeText(Vexo.gson.toJson(array))
        } catch (e: Exception) {
            logError(e, this)
        }
    }

    private fun load(): MutableList<FilterRule> {
        if (!file.exists()) return mutableListOf()
        return try {
            JsonParser.parseString(file.readText()).asJsonArray.map { element ->
                val obj = element.asJsonObject
                FilterRule(
                    obj.get("pattern").asString,
                    obj.get("replacement")?.asString,
                    obj.get("enabled")?.asBoolean ?: true,
                    obj.get("regex")?.asString
                )
            }.toMutableList()
        } catch (e: Exception) {
            logError(e, this)
            file.copyTo(File("${file.path}.bak"), overwrite = true)
            mutableListOf()
        }
    }
}
