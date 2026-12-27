package xyz.vexo.clickgui.components.settings

import kotlin.math.roundToInt
import gg.essential.elementa.components.UIContainer
import gg.essential.elementa.components.UIRoundedRectangle
import gg.essential.elementa.constraints.CenterConstraint
import gg.essential.elementa.dsl.*
import xyz.vexo.clickgui.components.GuiText
import xyz.vexo.clickgui.gpx
import xyz.vexo.clickgui.textScale
import xyz.vexo.clickgui.guiScale
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.config.impl.SliderSetting

/**
 * A component that displays a slider setting as a slider.
 *
 * @param setting The slider setting to display.
 * @param onUpdate The callback to call when the slider value changes.
 */
class SliderSettingComponent(
    private val setting: SliderSetting,
    private val onUpdate: (() -> Unit)? = null
) : UIContainer() {

    init {
        constrain {
            width = 100.percent()
            height = 42.gpx()
        }

        GuiText(setting.name).constrain {
            x = 12.gpx()
            y = 8.gpx()
            textScale = 1.textScale()
        }.setColor(Theme.textPrimary()) childOf this

        val valueText = GuiText(formatValue(setting.getCurrentValue())).constrain {
            x = 12.gpx(true)
            y = 8.gpx()
            textScale = 1.textScale()
        }.apply { setColor(Theme.accent()) } childOf this

        val sliderContainer = UIContainer().constrain {
            x = 12.gpx()
            y = 23.gpx()
            width = 100.percent() - 24.gpx()
            height = 14.gpx()
        } childOf this

        val sliderTrack = UIRoundedRectangle(2f).constrain {
            width = 100.percent()
            height = 4.gpx()
            y = CenterConstraint()
        }.setColor(Theme.sliderTrack()) childOf sliderContainer

        val startPercentage =
            ((setting.getCurrentValue() - setting.min) / (setting.max - setting.min)).toFloat()

        val sliderFill = UIRoundedRectangle(2f).constrain {
            width = (startPercentage * 100).percent()
            height = 4.gpx()
            y = CenterConstraint()
        }.setColor(Theme.accent()) childOf sliderTrack

        val handleGlow = UIRoundedRectangle(6f * guiScale).constrain {
            x = handleX(startPercentage, GLOW_SIZE)
            y = CenterConstraint()
            width = GLOW_SIZE.gpx()
            height = GLOW_SIZE.gpx()
        }.setColor(Theme.glow(80)) childOf sliderContainer

        val sliderHandle = UIRoundedRectangle(4f * guiScale).constrain {
            x = handleX(startPercentage, HANDLE_SIZE)
            y = CenterConstraint()
            width = HANDLE_SIZE.gpx()
            height = HANDLE_SIZE.gpx()
        }.setColor(Theme.handle()) childOf sliderContainer

        fun moveTo(mouseX: Float) {
            val percentage = (mouseX / sliderContainer.getWidth()).coerceIn(0f, 1f)
            val rawValue = setting.min + (setting.max - setting.min) * percentage
            val steps = ((rawValue - setting.min) / setting.increment).roundToInt()
            setting.updateValue(setting.min + steps * setting.increment)
            valueText.setText(formatValue(setting.getCurrentValue()))

            val actualPercentage =
                ((setting.getCurrentValue() - setting.min) / (setting.max - setting.min)).toFloat()
            sliderFill.setWidth((actualPercentage * 100).percent())
            sliderHandle.setX(handleX(actualPercentage, HANDLE_SIZE))
            handleGlow.setX(handleX(actualPercentage, GLOW_SIZE))
        }

        var dragging = false
        sliderContainer.onMouseClick { event ->
            dragging = true
            moveTo(event.absoluteX - sliderContainer.getLeft())
        }
        sliderContainer.onMouseDrag { mouseX, _, _ -> if (dragging) moveTo(mouseX) }
        sliderContainer.onMouseRelease {
            if (!dragging) return@onMouseRelease
            dragging = false
            onUpdate?.invoke()
        }
    }

    private fun handleX(percentage: Float, size: Float) = (percentage * 100).percent() - (size / 2f).gpx()

    private fun formatValue(value: Double): String {
        return when {
            setting.increment >= 1.0 -> String.format("%.0f", value)
            setting.increment >= 0.1 -> String.format("%.1f", value)
            setting.increment >= 0.01 -> String.format("%.2f", value)
            else -> String.format("%.3f", value)
        }
    }

    private companion object {
        const val HANDLE_SIZE = 8f
        const val GLOW_SIZE = 12f
    }
}
