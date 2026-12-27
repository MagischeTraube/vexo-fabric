package xyz.vexo.clickgui.components.settings

import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.config.impl.SelectorOption
import xyz.vexo.config.impl.SelectorSetting
import xyz.vexo.ui.Element
import xyz.vexo.ui.Size
import xyz.vexo.ui.SmoothFont
import xyz.vexo.ui.Text
import xyz.vexo.ui.column
import xyz.vexo.ui.stack
import xyz.vexo.ui.units

class SelectorButton<E>(private val setting: SelectorSetting<E>) : Element() where E : Enum<E>, E : SelectorOption {
    private val buttonWidth =
        (setting.options.maxOf { SmoothFont.REGULAR.width(it.displayName) } + 20f).coerceAtLeast(96f)

    init {
        width = buttonWidth.units
        height = HEIGHT.units
        background(4) { if (hovered) Theme.toggleOff() else Theme.control() }
        onClick = { if (screen.isPopupOpenFor(this)) screen.closePopup() else screen.openPopup(createDropdown(), this) }
        +Text { setting.getCurrentValue().displayName }
    }

    private fun createDropdown() = column {
        width = buttonWidth.units
        background(4, Theme::windowBorder, Theme::control)
        setting.options.forEach { +createOption(it) }
    }

    private fun createOption(option: E) = stack {
        val selected = option == setting.getCurrentValue()
        width = Size.Fill
        height = HEIGHT.units
        background(4) {
            when {
                selected -> Theme.cardActive()
                hovered -> Theme.toggleOff()
                else -> Theme.control()
            }
        }
        onClick = {
            setting.updateValue(option)
            this@SelectorButton.screen.closePopup()
        }
        +Text(option.displayName, color = if (selected) Theme::accent else Theme::textPrimary)
    }

    private companion object {
        const val HEIGHT = 20f
    }
}
