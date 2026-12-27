package xyz.vexo.ui

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import xyz.vexo.clickgui.GuiPrefs
import xyz.vexo.clickgui.theme.Theme

/** Screen made of [Element]s, which are laid out and drawn in units of [scale] GUI pixels. */
abstract class UiScreen(title: String) : Screen(Component.literal(title)) {
    protected abstract val scale: Float

    protected val root: Element = object : Element() {
        override val screen get() = this@UiScreen
    }

    var focusedElement: Element? = null
        private set

    private class Popup(val content: Element, val anchor: Element)

    private var popup: Popup? = null
    private var hoveredPath = emptyList<Element>()
    private var pressed: Element? = null

    protected open fun beforeLayout() = Unit

    fun focus(element: Element?) {
        val previous = focusedElement
        if (previous === element) return
        focusedElement = element
        previous?.onFocusChanged(false)
        element?.onFocusChanged(true)
    }

    /** Shows the content next to the anchor until something else is clicked. */
    fun openPopup(content: Element, anchor: Element) {
        popup = Popup(content, anchor)
    }

    fun closePopup() {
        popup = null
    }

    fun isPopupOpenFor(anchor: Element) = popup?.anchor === anchor

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        beforeLayout()
        root.layout(0f, 0f, width / scale, height / scale)
        popup?.let { placeNextTo(it.anchor, it.content, POPUP_GAP) }
        updateHovered(mouseX / scale, mouseY / scale)

        val canvas = Canvas(graphics, scale)
        root.draw(canvas)
        popup?.let {
            graphics.nextStratum()
            it.content.draw(canvas)
        }
        drawTooltip(canvas)
    }

    private fun updateHovered(x: Float, y: Float) {
        hoveredPath.forEach { it.hovered = false }
        hoveredPath = pathAt(x, y)
        hoveredPath.forEach { it.hovered = true }
    }

    private fun drawTooltip(canvas: Canvas) {
        if (!GuiPrefs.tooltips) return
        val anchor = hoveredPath.lastOrNull { it.tooltip.isNotBlank() } ?: return
        val tooltip = stack {
            padding = insets(7, 6)
            background(4, Theme::windowBorder, Theme::control)
            +WrappedText(anchor.tooltip).apply { width = (preferredWidth() + 1).coerceAtMost(MAX_TOOLTIP_WIDTH).units }
        }
        placeNextTo(anchor, tooltip, TOOLTIP_GAP)
        canvas.graphics.nextStratum()
        tooltip.draw(canvas)
    }

    /** Below the anchor, or above it when there is not enough space. */
    private fun placeNextTo(anchor: Element, element: Element, gap: Float) {
        val elementWidth = element.preferredWidth()
        val elementHeight = element.preferredHeight(elementWidth)
        val fitsBelow = anchor.bottom + gap + elementHeight <= root.bottom
        val left = anchor.left.coerceAtMost(root.right - elementWidth - EDGE_GAP).coerceAtLeast(EDGE_GAP)
        val top = if (fitsBelow) anchor.bottom + gap else (anchor.top - gap - elementHeight).coerceAtLeast(EDGE_GAP)
        element.layout(left, top, elementWidth, elementHeight)
    }

    private fun pathAt(x: Float, y: Float) = popup?.content?.pathAt(x, y)?.ifEmpty { null } ?: root.pathAt(x, y)

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        val x = event.x.toFloat() / scale
        val y = event.y.toFloat() / scale
        val path = pathAt(x, y)
        val openPopup = popup
        val previousFocus = focusedElement
        pressed = path.lastOrNull { it.onPress(x, y, event.button()) }
        if (popup === openPopup && openPopup != null && openPopup.content !in path) closePopup()
        if (focusedElement === previousFocus && previousFocus !in path) focus(null)
        return true
    }

    override fun mouseDragged(event: MouseButtonEvent, dragX: Double, dragY: Double): Boolean {
        pressed?.onDrag(event.x.toFloat() / scale, event.y.toFloat() / scale)
        return true
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        pressed = null
        return true
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        val path = pathAt(mouseX.toFloat() / scale, mouseY.toFloat() / scale)
        closePopup()
        return path.asReversed().any { it.onScroll(scrollY.toFloat()) }
    }

    override fun keyPressed(event: KeyEvent): Boolean = focusedElement?.onKey(event) == true || super.keyPressed(event)

    override fun charTyped(event: CharacterEvent): Boolean {
        focusedElement?.onChar(event)
        return focusedElement != null
    }

    override fun isInputCaptured() = focusedElement != null

    override fun isPauseScreen() = false

    override fun removed() = focus(null)

    private companion object {
        const val POPUP_GAP = 2f
        const val TOOLTIP_GAP = 5f
        const val EDGE_GAP = 4f
        const val MAX_TOOLTIP_WIDTH = 240f
    }
}
