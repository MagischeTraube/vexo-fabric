package xyz.vexo.features.impl.mining.upgrades

import java.awt.Color
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.ui.Canvas
import xyz.vexo.ui.Element
import xyz.vexo.ui.Size
import xyz.vexo.ui.SmoothFont
import xyz.vexo.ui.Text
import xyz.vexo.ui.stack
import xyz.vexo.ui.units

private const val CIRCLE_SIZE = 16f
private const val LINE_WIDTH = 2f
private val OPAQUE_WINDOW = Color(18, 18, 26)

/** Circle at the start of a row. */
abstract class RowMarker : Element() {
    init {
        width = WIDTH.units
        height = Size.Fill
    }

    protected fun circle(border: () -> Color, fill: () -> Color, textColor: () -> Color, text: () -> String) = stack {
        width = CIRCLE_SIZE.units
        height = CIRCLE_SIZE.units
        background(CIRCLE_SIZE / 2, border, fill)
        +Text(0.85f, SmoothFont.BOLD, textColor, text)
    }

    companion object {
        const val WIDTH = CIRCLE_SIZE
    }
}

class ObtainedMarker : RowMarker() {
    init {
        +circle(Theme::success, Theme::success, { OPAQUE_WINDOW }) { "✔" }
    }
}

/**
 * Number of an upgrade that is still to buy, joined to the ones above and below by a line.
 * While the row is hovered it shows the check mark that a click sets.
 */
class StepMarker(private val number: Int, private val count: Int, isRowHovered: () -> Boolean) : RowMarker() {
    init {
        +circle(
            border = { if (isRowHovered()) Theme.success() else if (number == 1) Theme.accent() else Theme.toggleOff() },
            fill = { if (number == 1 && !isRowHovered()) Theme.accent() else OPAQUE_WINDOW },
            textColor = { if (isRowHovered()) Theme.success() else Theme.textPrimary() }
        ) { if (isRowHovered()) "✔" else "$number" }
    }

    override fun drawContent(canvas: Canvas) {
        val x = left + (actualWidth - LINE_WIDTH) / 2
        val center = top + actualHeight / 2
        if (number > 1) canvas.fill(x, top, LINE_WIDTH, center - top, Theme.toggleOff())
        if (number < count) canvas.fill(x, center, LINE_WIDTH, bottom - center, Theme.toggleOff())
    }
}
