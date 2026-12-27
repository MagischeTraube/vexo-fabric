package xyz.vexo.ui

import xyz.vexo.clickgui.theme.Theme

/** Column that scrolls when its content is too high. The scroll bar is drawn inside the right [padding]. */
class ScrollArea(private val showBar: Boolean = true) : Element(Direction.COLUMN) {
    private var target = 0f
    private var smoothOffset = SmoothFloat { target }
    private var maxOffset = 0f
    private var grabbedAt = 0f

    val offset get() = target

    init {
        width = Size.Fill
        height = Size.Fill
        clip = true
    }

    fun jumpTo(offset: Float) {
        target = offset
        smoothOffset = SmoothFloat { target }
    }

    override fun layoutChildren(left: Float, top: Float, width: Float, height: Float) {
        maxOffset = (contentHeight(width) - height).coerceAtLeast(0f)
        target = target.coerceIn(0f, maxOffset)
        super.layoutChildren(left, top - smoothOffset.get().coerceAtMost(maxOffset), width, height)
    }

    override fun onScroll(amount: Float): Boolean {
        if (maxOffset == 0f) return false
        target = (target - amount * SCROLL_STEP).coerceIn(0f, maxOffset)
        return true
    }

    override fun onPress(x: Float, y: Float, button: Int): Boolean {
        if (!showBar || maxOffset == 0f || x < right - padding.right) return super.onPress(x, y, button)
        grabbedAt = if (y in barTop..barTop + barHeight) y - barTop else barHeight / 2
        onDrag(x, y)
        return true
    }

    override fun onDrag(x: Float, y: Float) {
        target = ((y - grabbedAt - top) / (actualHeight - barHeight) * maxOffset).coerceIn(0f, maxOffset)
    }

    override fun drawContent(canvas: Canvas) {
        if (showBar && maxOffset > 0f) {
            canvas.fill(right - BAR_INSET - BAR_WIDTH, barTop, BAR_WIDTH, barHeight, Theme.toggleOff(), BAR_WIDTH / 2)
        }
    }

    private val barHeight get() = (actualHeight * actualHeight / (actualHeight + maxOffset)).coerceAtLeast(MIN_BAR_HEIGHT)
    private val barTop get() = top + target / maxOffset * (actualHeight - barHeight)

    private companion object {
        const val SCROLL_STEP = 30f
        const val BAR_WIDTH = 3f
        const val BAR_INSET = 4f
        const val MIN_BAR_HEIGHT = 12f
    }
}
