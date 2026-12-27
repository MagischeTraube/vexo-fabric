package xyz.vexo.clickgui.components.settings

import gg.essential.elementa.UIComponent
import gg.essential.elementa.components.UIContainer
import gg.essential.elementa.components.UIRoundedRectangle
import gg.essential.elementa.constraints.*
import gg.essential.elementa.dsl.*
import xyz.vexo.clickgui.components.GuiText
import xyz.vexo.clickgui.components.guiTextInput
import xyz.vexo.clickgui.gpx
import xyz.vexo.clickgui.textScale
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.clickgui.theme.Theme.withAlpha
import xyz.vexo.clickgui.theme.colorTo
import xyz.vexo.config.impl.StringSetting

/**
 * A component that displays a string setting as a text input.
 *
 * @param setting The string setting to display.
 */
class StringSettingComponent(
    private val setting: StringSetting
) : UIContainer() {

    init {
        constrain {
            width = 100.percent()
            height = 52.gpx()
        }

        GuiText(setting.name).constrain {
            x = 12.gpx()
            y = 8.gpx()
            textScale = 1.textScale()
        }.setColor(Theme.textPrimary()) childOf this

        createTextInput() childOf this
    }

    private fun createTextInput(): UIComponent {
        val container = UIContainer().constrain {
            x = 12.gpx()
            y = 24.gpx()
            width = 100.percent() - 24.gpx()
            height = 22.gpx()
        }

        val glow = UIRoundedRectangle(5f).constrain {
            x = (-1).pixels()
            y = (-1).pixels()
            width = 100.percent() + 2.pixels()
            height = 100.percent() + 2.pixels()
        }.setColor(Theme.accent().withAlpha(0)) childOf container

        UIRoundedRectangle(4f).constrain {
            width = 100.percent()
            height = 100.percent()
        }.setColor(Theme.control()) childOf container

        val textInput = guiTextInput(setting.getCurrentValue()).constrain {
            x = 8.gpx()
            y = CenterConstraint() + 1.gpx()
            width = 100.percent() - 16.gpx()
            height = 10.gpx()
        }.apply {
            setTextScale(1.textScale())
        } childOf container

        container.onMouseClick {
            textInput.grabWindowFocus()
            it.stopPropagation()
        }

        textInput.onFocus { glow.colorTo(Theme.glow(200)) }

        textInput.onUpdate { text ->
            setting.updateValue(text.replace("&&", "§"))
        }

        textInput.onFocusLost {
            glow.colorTo(Theme.accent().withAlpha(0))
            textInput.setText(setting.getCurrentValue())
        }

        return container
    }
}
