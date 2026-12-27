package xyz.vexo.clickgui.components

import gg.essential.elementa.UIComponent
import gg.essential.elementa.components.UIContainer
import gg.essential.elementa.components.UIWrappedText
import gg.essential.elementa.components.Window
import gg.essential.elementa.dsl.*
import xyz.vexo.clickgui.theme.GuiFont
import xyz.vexo.clickgui.GuiPrefs
import xyz.vexo.clickgui.gpx
import xyz.vexo.clickgui.textScale
import xyz.vexo.clickgui.guiScale
import xyz.vexo.clickgui.theme.Theme

object Tooltip {
    private const val MAX_TEXT_WIDTH = 240f
    private const val PADDING = 7f
    private var holder: UIContainer? = null
    private var background: UIComponent? = null
    private var label: UIWrappedText? = null

    fun attach(window: Window) {
        detach()
        val h = ClickThroughContainer().constrain {
            width = 20.gpx()
            height = 24.gpx()
        } childOf window

        val bg = BorderedPanel(4f, Theme.control()).constrain {
            width = 100.percent()
            height = 100.percent()
        } childOf h

        val text = guiWrappedText("").constrain {
            x = PADDING.gpx()
            y = PADDING.gpx()
            width = MAX_TEXT_WIDTH.gpx()
            textScale = 1.textScale()
        }.apply {
            setColor(Theme.textPrimary())
        } childOf h

        h.hide(instantly = true)
        holder = h
        background = bg
        label = text
    }

    /**
     * Shows the tooltip with the given text at the position of the anchor component.
     *
     * @param text The text to display in the tooltip.
     * @param anchor The component to position the tooltip relative to.
     */
    fun show(text: String, anchor: UIComponent) {
        if (!GuiPrefs.tooltips || text.isBlank()) return
        val h = holder ?: return
        label?.setText(text)

        val win = Window.of(h)

        val textWidth = (text.width(fontProvider = GuiFont.regular) + 1f).coerceAtMost(MAX_TEXT_WIDTH)
        label?.setWidth(textWidth.gpx())
        val width = (textWidth + 2 * PADDING) * guiScale
        val height = (label?.getHeight() ?: 0f) + 2 * PADDING * guiScale

        h.setWidth(width.pixels())
        h.setHeight(height.pixels())

        val gapX = 8f * guiScale
        val gapY = 5f * guiScale

        var x = anchor.getLeft() + gapX
        var y = anchor.getBottom() + gapY

        if (x + width > win.getWidth()) {
            x = (win.getWidth() - width - 4f).coerceAtLeast(4f)
        }

        if (y + height > win.getHeight()) {
            y = (anchor.getTop() - height - gapY).coerceAtLeast(4f)
        }

        x = x.coerceIn(4f, (win.getWidth() - width - 4f).coerceAtLeast(4f))
        y = y.coerceIn(4f, (win.getHeight() - height - 4f).coerceAtLeast(4f))

        h.setX(x.pixels())
        h.setY(y.pixels())

        Window.enqueueRenderOperation {
            h.unhide()
        }
    }

    fun hide() {
        val h = holder ?: return

        Window.enqueueRenderOperation {
            h.hide(instantly = true)
        }
    }

    fun detach() {
        val h = holder ?: return

        Window.enqueueRenderOperation {
            h.parent.removeChild(h)
        }

        holder = null
        background = null
        label = null
    }
}

private class ClickThroughContainer : UIContainer() {
    override fun isPointInside(x: Float, y: Float) = false
}
