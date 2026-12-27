package xyz.vexo.clickgui.components

import java.awt.Color
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.clickgui.theme.Theme.withAlpha
import xyz.vexo.ui.Canvas
import xyz.vexo.ui.CornerColors
import xyz.vexo.ui.Direction
import xyz.vexo.ui.DragArea
import xyz.vexo.ui.Element
import xyz.vexo.ui.Size
import xyz.vexo.ui.units

class ColorPicker(
    initial: Color,
    allowAlpha: Boolean,
    boxHeight: Float = 100f,
    private val onChange: (Color) -> Unit
) : Element(Direction.COLUMN) {
    private var hue: Float
    private var saturation: Float
    private var brightness: Float
    private var alpha = initial.alpha / 255f

    init {
        val hsb = Color.RGBtoHSB(initial.red, initial.green, initial.blue, null)
        hue = hsb[0]
        saturation = hsb[1]
        brightness = hsb[2]

        width = Size.Fill
        gap = 10f
        +HueBar()
        +ShadeBox(boxHeight)
        if (allowAlpha) +AlphaBar()
    }

    private fun opaqueColor() = Color.getHSBColor(hue, saturation, brightness)

    private fun report() = onChange(opaqueColor().withAlpha((alpha * 255).toInt()))

    private abstract inner class Bar : DragArea() {
        init {
            width = Size.Fill
            height = 14.units
        }

        protected fun drawHandle(canvas: Canvas, position: Float) = canvas.fill(
            left + position * actualWidth - HANDLE_WIDTH / 2, top, HANDLE_WIDTH, actualHeight, Theme.handle(), HANDLE_WIDTH / 2
        )
    }

    private inner class HueBar : Bar() {
        private val colors = (0..6).map { Color.getHSBColor(it / 6f, 1f, 1f) }

        override fun onMove(x: Float, y: Float) {
            hue = x
            report()
        }

        override fun drawContent(canvas: Canvas) {
            val segment = actualWidth / (colors.size - 1)
            colors.zipWithNext().forEachIndexed { i, (start, end) ->
                canvas.gradient(left + i * segment, top, segment, actualHeight, CornerColors.horizontal(start, end))
            }
            drawHandle(canvas, hue)
        }
    }

    private inner class AlphaBar : Bar() {
        override fun onMove(x: Float, y: Float) {
            alpha = x
            report()
        }

        override fun drawContent(canvas: Canvas) {
            val color = opaqueColor()
            canvas.gradient(left, top, actualWidth, actualHeight, CornerColors.horizontal(color.withAlpha(0), color))
            drawHandle(canvas, alpha)
        }
    }

    /** Saturation from left to right, brightness from bottom to top. */
    private inner class ShadeBox(boxHeight: Float) : DragArea() {
        init {
            width = Size.Fill
            height = boxHeight.units
        }

        override fun onMove(x: Float, y: Float) {
            saturation = x
            brightness = 1 - y
            report()
        }

        override fun drawContent(canvas: Canvas) {
            val fullColor = Color.getHSBColor(hue, 1f, 1f)
            canvas.gradient(left, top, actualWidth, actualHeight, CornerColors.horizontal(Color.WHITE, fullColor))
            canvas.gradient(left, top, actualWidth, actualHeight, CornerColors.vertical(Color.BLACK.withAlpha(0), Color.BLACK))
            canvas.fill(
                left + saturation * actualWidth - POINTER_SIZE / 2, top + (1 - brightness) * actualHeight - POINTER_SIZE / 2,
                POINTER_SIZE, POINTER_SIZE, Color.WHITE, POINTER_SIZE / 2
            )
        }
    }

    private companion object {
        const val HANDLE_WIDTH = 6f
        const val POINTER_SIZE = 12f
    }
}
