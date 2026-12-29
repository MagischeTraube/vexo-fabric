package xyz.vexo.features.impl.chat.filter

class MessagePattern(val text: String) {
    /** False for patterns such as `*` that would catch nearly every message. */
    val hasFixedText = text.replace(tokenRegex, "").isNotBlank()

    private val placeholderNames = mutableListOf<String>()
    private val regex: Regex = buildRegex()

    private fun buildRegex(): Regex {
        val regex = StringBuilder()
        var last = 0
        tokenRegex.findAll(text).forEach { token ->
            regex.append(Regex.escape(text.substring(last, token.range.first)))
            if (token.value == WILDCARD) {
                regex.append(".*")
            } else {
                placeholderNames += token.groupValues[1]
                regex.append("(.+)")
            }
            last = token.range.last + 1
        }
        regex.append(Regex.escape(text.substring(last)))
        return Regex(regex.toString(), RegexOption.IGNORE_CASE)
    }

    fun matches(message: String) = regex.containsMatchIn(message)

    fun placeholders(message: String): Map<String, String>? {
        val match = regex.find(message) ?: return null
        return placeholderNames.withIndex().associate { (index, name) -> name to match.groupValues[index + 1] } +
            ("message" to message)
    }

    companion object {
        private const val WILDCARD = "*"
        private val tokenRegex = Regex("""\{([A-Za-z0-9]+)}|\*""")
        private val numberRegex = Regex("""\d[\d,.]*""")

        fun similarTo(message: String) = MessagePattern(message.trim().replace(numberRegex, WILDCARD))
    }
}
