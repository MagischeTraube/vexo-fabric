package xyz.vexo.ui

import java.awt.Color
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent

sealed interface Size {
    /** As large as the content. */
    data object Fit : Size

    /** Takes the space its siblings leave, shared equally with other filling siblings. */
    data object Fill : Size

    data class Fixed(val units: Float) : Size
}

val Number.units: Size get() = Size.Fixed(toFloat())

enum class Direction { ROW, COLUMN, STACK }

data class Insets(val left: Float = 0f, val top: Float = 0f, val right: Float = 0f, val bottom: Float = 0f)

fun insets(horizontal: Number = 0, vertical: Number = 0) =
    Insets(horizontal.toFloat(), vertical.toFloat(), horizontal.toFloat(), vertical.toFloat())

/**
 * Building block of a [UiScreen]. Rows center their children vertically, columns align them left and stacks center them.
 * The layout is computed every frame, so sizes, visibility and colors may change at any time.
 */
open class Element(private val direction: Direction = Direction.STACK) {
    var width: Size = Size.Fit
    var height: Size = Size.Fit
    var padding = Insets()
    var gap = 0f
    var clip = false
    var visible: () -> Boolean = { true }
    var tooltip = ""
    var onClick: ((button: Int) -> Unit)? = null

    var left = 0f
        private set
    var top = 0f
        private set
    var actualWidth = 0f
        private set
    var actualHeight = 0f
        private set
    val right get() = left + actualWidth
    val bottom get() = top + actualHeight

    var hovered = false
        internal set
    val focused get() = screen.focusedElement === this
    open val screen: UiScreen get() = checkNotNull(parent) { "Element is not part of a screen" }.screen

    private var parent: Element? = null
    private val children = mutableListOf<Element>()
    protected val visibleChildren get() = children.filter { it.visible() }

    private var background: SmoothColor? = null
    private var border: SmoothColor? = null
    private var radius = 0f

    operator fun <E : Element> E.unaryPlus(): E = also(this@Element::add)

    fun add(child: Element) {
        child.parent = this
        children += child
    }

    fun remove(child: Element) {
        children -= child
    }

    fun clear() = children.clear()

    /** The border is drawn around the element, outside its bounds. */
    fun background(radius: Number = 0, border: (() -> Color)? = null, color: () -> Color) {
        this.radius = radius.toFloat()
        this.border = border?.let { SmoothColor(it) }
        background = SmoothColor(color)
    }

    fun preferredWidth(): Float = when (val size = width) {
        is Size.Fixed -> size.units
        Size.Fill -> 0f
        Size.Fit -> padding.left + contentWidth() + padding.right
    }

    fun preferredHeight(width: Float): Float = when (val size = height) {
        is Size.Fixed -> size.units
        Size.Fill -> 0f
        Size.Fit -> padding.top + contentHeight(width - padding.left - padding.right) + padding.bottom
    }

    protected open fun contentWidth(): Float {
        val widths = visibleChildren.map { it.preferredWidth() }
        return if (direction == Direction.ROW) widths.sum() + gaps(widths.size) else widths.maxOrNull() ?: 0f
    }

    protected open fun contentHeight(width: Float): Float {
        val shown = visibleChildren
        val heights = shown.zip(widthsOf(shown, width)) { child, childWidth -> child.preferredHeight(childWidth) }
        return if (direction == Direction.COLUMN) heights.sum() + gaps(heights.size) else heights.maxOrNull() ?: 0f
    }

    fun layout(left: Float, top: Float, width: Float, height: Float) {
        this.left = left
        this.top = top
        actualWidth = width
        actualHeight = height
        layoutChildren(
            left + padding.left, top + padding.top,
            width - padding.left - padding.right, height - padding.top - padding.bottom
        )
    }

    protected open fun layoutChildren(left: Float, top: Float, width: Float, height: Float) {
        val shown = visibleChildren
        val widths = widthsOf(shown, width)
        val heights = heightsOf(shown, widths, height)
        var x = left
        var y = top
        shown.forEachIndexed { i, child ->
            val childLeft = if (direction == Direction.STACK) left + (width - widths[i]) / 2 else x
            val childTop = if (direction == Direction.COLUMN) y else top + (height - heights[i]) / 2
            child.layout(childLeft, childTop, widths[i], heights[i])
            if (direction == Direction.ROW) x += widths[i] + gap
            y += heights[i] + gap
        }
    }

    private fun widthsOf(shown: List<Element>, available: Float) =
        fill(shown.map { it.width }, shown.map { it.preferredWidth() }, available, Direction.ROW)

    private fun heightsOf(shown: List<Element>, widths: List<Float>, available: Float) =
        fill(shown.map { it.height }, shown.zip(widths) { child, width -> child.preferredHeight(width) }, available, Direction.COLUMN)

    private fun fill(sizes: List<Size>, preferred: List<Float>, available: Float, sharedIn: Direction): List<Float> {
        val share = if (direction != sharedIn) available
        else (available - preferred.sum() - gaps(sizes.size)) / sizes.count { it == Size.Fill }.coerceAtLeast(1)
        return sizes.zip(preferred) { size, value -> if (size == Size.Fill) share.coerceAtLeast(0f) else value }
    }

    private fun gaps(count: Int) = gap * (count - 1).coerceAtLeast(0)

    fun draw(canvas: Canvas) {
        border?.let { canvas.fill(left - 1, top - 1, actualWidth + 2, actualHeight + 2, it.get(), radius + 1) }
        background?.let { canvas.fill(left, top, actualWidth, actualHeight, it.get(), radius) }
        drawContent(canvas)
        if (clip) canvas.clip(left, top, actualWidth, actualHeight) { drawChildren(canvas) } else drawChildren(canvas)
    }

    private fun drawChildren(canvas: Canvas) =
        visibleChildren.filter { !clip || it.bottom > top && it.top < bottom }.forEach { it.draw(canvas) }

    protected open fun drawContent(canvas: Canvas) = Unit

    /** The elements below the given point, from this one to the innermost. */
    fun pathAt(x: Float, y: Float): List<Element> {
        if (!visible() || x < left || x >= right || y < top || y >= bottom) return emptyList()
        val inner = children.asReversed().firstNotNullOfOrNull { child -> child.pathAt(x, y).ifEmpty { null } }
        return listOf(this) + inner.orEmpty()
    }

    /** Returns whether the press was handled; otherwise the surrounding element gets it. */
    open fun onPress(x: Float, y: Float, button: Int): Boolean {
        val action = onClick ?: return false
        action(button)
        return true
    }

    open fun onDrag(x: Float, y: Float) = Unit
    open fun onScroll(amount: Float): Boolean = false
    open fun onKey(event: KeyEvent): Boolean = false
    open fun onChar(event: CharacterEvent) = Unit
    open fun onFocusChanged(focused: Boolean) = Unit
}

fun row(init: Element.() -> Unit = {}) = Element(Direction.ROW).apply(init)
fun column(init: Element.() -> Unit = {}) = Element(Direction.COLUMN).apply(init)
fun stack(init: Element.() -> Unit = {}) = Element(Direction.STACK).apply(init)
