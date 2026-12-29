package xyz.vexo.utils.chestprofit

import xyz.vexo.utils.formatCompact
import java.awt.Color
import net.minecraft.client.gui.GuiGraphicsExtractor
import xyz.vexo.clickgui.clickGuiScale
import xyz.vexo.clickgui.components.divider
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.ui.Canvas
import xyz.vexo.ui.Element
import xyz.vexo.ui.Insets
import xyz.vexo.ui.Size
import xyz.vexo.ui.SmoothFont
import xyz.vexo.ui.Text
import xyz.vexo.ui.column
import xyz.vexo.ui.insets
import xyz.vexo.ui.row
import xyz.vexo.ui.stack
import xyz.vexo.ui.units
import xyz.vexo.utils.PanelSide

class BreakdownPanel(private val breakdown: Breakdown, private val anyApiError: Boolean) {
    private val rows = mutableListOf<Element>()

    private val panel = column {
        background(6, Theme::windowBorder, Theme::window)
        +createHeader()
        +divider()
        +column {
            width = Size.Fill
            padding = insets(SIDE_PADDING, 9)
            gap = 6f
            +sectionTitle("Loot")
            breakdown.loot.forEach { +createEntryRow(it, "+", Theme::success) }
            +stack { height = 2.units }
            +sectionTitle("Cost")
            if (breakdown.costs.isEmpty()) +Text("None", color = Theme::textMuted)
            breakdown.costs.forEach { cost ->
                +createEntryRow(cost, "-", Theme::danger)
                cost.parts.forEach { +createEntryRow(it, "-", Theme::danger, indent = 8f) }
            }
        }
        +divider()
        +createProfitRow()
    }

    init {
        val contentWidth = rows.maxOf { it.preferredWidth() }.coerceAtLeast(MIN_CONTENT_WIDTH)
        rows.forEach { it.width = Size.Fill }
        panel.width = (contentWidth + 2 * SIDE_PADDING).units
    }

    /** Shrinks the panel if there is too little space on its side of the GUI. */
    fun draw(graphics: GuiGraphicsExtractor, guiLeft: Int, guiTop: Int, guiWidth: Int, screenWidth: Int, side: PanelSide) {
        val panelWidth = panel.preferredWidth()
        val spaceLeft = guiLeft - 2 * GUI_GAP
        val spaceRight = screenWidth - guiLeft - guiWidth - 2 * GUI_GAP
        val isLeft = side == PanelSide.LEFT ||
            side == PanelSide.AUTO && panelWidth * clickGuiScale() > spaceRight && spaceLeft > spaceRight
        val scale = clickGuiScale().coerceAtMost((if (isLeft) spaceLeft else spaceRight) / panelWidth).coerceAtLeast(MIN_SCALE)

        val left = if (isLeft) guiLeft - GUI_GAP - panelWidth * scale else guiLeft + guiWidth + GUI_GAP
        panel.layout(left / scale, guiTop / scale, panelWidth, panel.preferredHeight(panelWidth))
        panel.draw(Canvas(graphics, scale))
    }

    private fun createHeader() = row {
        width = Size.Fill
        height = 30.units
        padding = insets(horizontal = SIDE_PADDING)
        +contentRow(
            Text("Profit Breakdown", 1.2f, SmoothFont.BOLD, Theme::accent),
            Text(if (anyApiError) "API error" else "", color = Theme::danger)
        )
    }

    private fun createProfitRow() = row {
        width = Size.Fill
        height = 28.units
        padding = insets(horizontal = SIDE_PADDING)
        val profit = breakdown.total
        +contentRow(
            Text("Profit", font = SmoothFont.BOLD),
            Text(
                (if (profit > 0) "+" else "") + formatCompact(profit),
                1.2f, SmoothFont.BOLD, if (profit >= 0) Theme::success else Theme::danger
            )
        )
    }

    private fun sectionTitle(title: String) = Text(title, font = SmoothFont.BOLD, color = Theme::accentText)

    private fun createEntryRow(entry: Entry, sign: String, valueColor: () -> Color, indent: Float = 0f): Element {
        val value = when {
            entry.error -> Text("No price", color = Theme::danger)
            entry.value == 0L -> Text("0", color = Theme::textMuted)
            else -> Text(sign + formatCompact(entry.value), color = valueColor)
        }
        val label = Text(entry.label, color = { entry.color?.let(::Color) ?: Theme.textPrimary() })
        return contentRow(label, value).apply { padding = Insets(left = indent) }
    }

    private fun contentRow(label: Text, value: Text) = row {
        gap = 6f
        +label
        +stack { width = Size.Fill }
        +value
    }.also(rows::add)

    private companion object {
        const val SIDE_PADDING = 12f
        const val MIN_CONTENT_WIDTH = 150f
        const val GUI_GAP = 4f
        const val MIN_SCALE = 0.5f
    }
}
