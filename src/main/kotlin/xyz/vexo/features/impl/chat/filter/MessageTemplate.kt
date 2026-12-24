package xyz.vexo.features.impl.chat.filter

object MessageTemplate {
    private val colorCodeRegex = Regex("""&([0-9a-fk-or])""", RegexOption.IGNORE_CASE)
    private val placeholderRegex = Regex("""\{(\w+)}""")

    fun formatChatMessage(template: String, values: Map<String, String>): String =
        template
            .replace(colorCodeRegex) { "§${it.groupValues[1]}" }
            .replace(placeholderRegex) { values[it.groupValues[1]] ?: it.value }
}
