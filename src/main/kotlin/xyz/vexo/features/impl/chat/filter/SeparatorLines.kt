package xyz.vexo.features.impl.chat.filter

import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FormattedText
import net.minecraft.network.chat.Style
import xyz.vexo.utils.removeFormatting
import java.util.Optional

object SeparatorLines {
    private val separatorRegex = Regex("""▬{5,}|-{5,}""")

    fun isIn(message: String) = message.isBlank() || separatorRegex.containsMatchIn(message)

    fun removeFrom(message: Component): Component? {
        val fullText = message.string
        if (!hasText(fullText)) return null

        val separatorPositions = separatorRegex.findAll(fullText).flatMap { it.range }
        val emptyLinePositions = fullText.indices.filter { isPartOfEmptyLine(fullText, it) }
        return removeCharacters(message, separatorPositions.toSet() + emptyLinePositions)
    }

    private fun hasText(text: String) =
        text.replace(separatorRegex, "").removeFormatting().isNotBlank()

    private fun isPartOfEmptyLine(fullText: String, position: Int): Boolean {
        if (!fullText[position].isWhitespace()) return false

        val textBefore = fullText.substring(0, position)
        val textAfter = fullText.substring(position)
        val currentLine = textBefore.substringAfterLast('\n') + textAfter.substringBefore('\n')
        return !hasText(currentLine) || !hasText(textAfter)
    }

    private fun removeCharacters(message: Component, positions: Set<Int>): Component {
        val cleanedMessage = Component.empty()
        var sectionStart = 0

        message.visit(FormattedText.StyledContentConsumer<Unit> { style, sectionText ->
            val cleanedText = sectionText.filterIndexed { index, _ -> sectionStart + index !in positions }
            cleanedMessage.append(Component.literal(cleanedText).withStyle(style))
            sectionStart += sectionText.length
            Optional.empty()
        }, Style.EMPTY)

        return cleanedMessage
    }
}
