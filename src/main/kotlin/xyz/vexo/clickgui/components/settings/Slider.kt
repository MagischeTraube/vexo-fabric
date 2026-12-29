package xyz.vexo.clickgui.components.settings

import xyz.vexo.utils.formatNumber
import java.awt.Color
import kotlin.math.roundToInt
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.config.impl.SliderSetting
import xyz.vexo.ui.Canvas
import xyz.vexo.ui.DragArea
import xyz.vexo.ui.Size
import xyz.vexo.ui.Text
import xyz.vexo.ui.units

class Slider(private val setting: SliderSetting) : DragArea() {
    val valueText = Text(color = Theme::accent) { formatValue(setting.getCurrentValue()) }

    init {
        width = Size.Fill
        height = 14.units
    }

    override fun onMove(x: Float, y: Float) {
        val steps = ((setting.max - setting.min) * x / setting.increment).roundToInt()
        setting.updateValue(setting.min + steps * setting.increment)
    }

    override fun drawContent(canvas: Canvas) {
        val position = ((setting.getCurrentValue() - setting.min) / (setting.max - setting.min)).toFloat() * actualWidth
        val centerY = top + actualHeight / 2
        fun drawTrack(width: Float, color: Color) =
            canvas.fill(left, centerY - TRACK_HEIGHT / 2, width, TRACK_HEIGHT, color, TRACK_HEIGHT / 2)
        fun drawHandle(size: Float, color: Color) =
            canvas.fill(left + position - size / 2, centerY - size / 2, size, size, color, size / 2)

        drawTrack(actualWidth, Theme.sliderTrack())
        drawTrack(position, Theme.accent())
        drawHandle(GLOW_SIZE, Theme.glow(80))
        drawHandle(HANDLE_SIZE, Theme.handle())
    }

    private fun formatValue(value: Double): String {
        val decimals = when {
            setting.increment >= 1.0 -> 0
            setting.increment >= 0.1 -> 1
            setting.increment >= 0.01 -> 2
            else -> 3
        }
        return formatNumber(value, decimals)
    }

    private companion object {
        const val TRACK_HEIGHT = 4f
        const val HANDLE_SIZE = 8f
        const val GLOW_SIZE = 12f
    }
}
