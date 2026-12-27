package xyz.vexo.ui

import java.awt.Color
import xyz.vexo.clickgui.theme.Theme

/** One line of text, cut off where it does not fit. */
class Text(
    private val scale: Float = 1f,
    private val font: SmoothFont = SmoothFont.REGULAR,
    color: () -> Color = Theme::textPrimary,
    private val text: () -> String
) : Element() {
    private val color = SmoothColor(color)

    constructor(
        text: String,
        scale: Float = 1f,
        font: SmoothFont = SmoothFont.REGULAR,
        color: () -> Color = Theme::textPrimary
    ) : this(scale, font, color, { text })

    override fun contentWidth() = font.width(text()) * scale
    override fun contentHeight(width: Float) = SmoothFont.LINE_HEIGHT * scale

    override fun drawContent(canvas: Canvas) {
        fun drawText() = font.draw(canvas, text(), left, top, scale, color.get())
        if (contentWidth() <= actualWidth + 1) drawText()
        else canvas.clip(left, top - 2, actualWidth, actualHeight + 4) { drawText() }
    }
}

class WrappedText(private val text: String, private val color: () -> Color = Theme::textPrimary) : Element() {
    private val font = SmoothFont.REGULAR
    private var lines = emptyList<String>()
    private var linesWidth = -1f

    override fun contentWidth() = font.width(text)
    override fun contentHeight(width: Float) = linesFor(width).size * LINE_SPACING

    override fun drawContent(canvas: Canvas) = linesFor(actualWidth).forEachIndexed { index, line ->
        font.draw(canvas, line, left, top + index * LINE_SPACING, 1f, color())
    }

    private fun linesFor(width: Float): List<String> {
        if (width != linesWidth) {
            lines = font.wrap(text, width)
            linesWidth = width
        }
        return lines
    }

    private companion object {
        const val LINE_SPACING = 12.5f
    }
}
