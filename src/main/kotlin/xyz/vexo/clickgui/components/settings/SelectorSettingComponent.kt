package xyz.vexo.clickgui.components.settings

import gg.essential.elementa.components.UIContainer
import gg.essential.elementa.components.UIRoundedRectangle
import gg.essential.elementa.components.UIText
import gg.essential.elementa.components.Window
import gg.essential.elementa.constraints.CenterConstraint
import gg.essential.elementa.dsl.*
import xyz.vexo.clickgui.components.GuiText
import xyz.vexo.clickgui.components.BorderedPanel
import xyz.vexo.clickgui.gpx
import xyz.vexo.clickgui.textScale
import xyz.vexo.clickgui.guiScale
import xyz.vexo.clickgui.theme.GuiFont
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.clickgui.theme.colorTo
import xyz.vexo.config.impl.SelectorOption
import xyz.vexo.config.impl.SelectorSetting

/**
 * A component that displays an enum-backed selector setting as a selector button.
 *
 * @param setting The selector setting to display.
 * @param onUpdate The callback to call when the selector value changes.
 */
class SelectorSettingComponent<E>(
    private val setting: SelectorSetting<E>,
    private val onUpdate: (() -> Unit)? = null
) : UIContainer() where E : Enum<E>, E : SelectorOption {

    private val buttonWidth =
        (setting.options.maxOf { it.displayName.width(fontProvider = GuiFont.regular) } + 20f).coerceAtLeast(96f)
    private var dropdownOpen = false
    private var dropdownContainer: UIContainer? = null
    private var windowListenerAdded = false

    init {
        constrain {
            width = 100.percent()
            height = 30.gpx()
        }

        GuiText(setting.name).constrain {
            x = 12.gpx()
            y = CenterConstraint()
            textScale = 1.textScale()
        }.setColor(Theme.textPrimary()) childOf this

        val selectorButton = UIContainer().constrain {
            x = 12.gpx(true)
            y = CenterConstraint()
            width = buttonWidth.gpx()
            height = 20.gpx()
        } childOf this

        val selectorBackground = UIRoundedRectangle(4f).constrain {
            width = 100.percent()
            height = 100.percent()
        }.setColor(Theme.control()) childOf selectorButton

        val selectorText = GuiText(setting.getCurrentValue().displayName).constrain {
            x = CenterConstraint()
            y = CenterConstraint()
            textScale = 1.textScale()
        }.apply { setColor(Theme.textPrimary()) } childOf selectorButton

        selectorButton.onMouseEnter { selectorBackground.colorTo(Theme.toggleOff()) }
        selectorButton.onMouseLeave { selectorBackground.colorTo(Theme.control()) }

        selectorButton.onMouseClick { event ->
            event.stopPropagation()
            if (dropdownOpen) closeDropdown() else openDropdown(selectorButton, selectorText)
        }
    }

    private fun openDropdown(selectorButton: UIContainer, selectorText: UIText) {
        val window = Window.of(this)

        val rowHeight = 20f * guiScale
        val dropdownHeight = setting.options.size * rowHeight
        val gap = 2f * guiScale
        val below = selectorButton.getBottom() + gap
        val fitsBelow = below + dropdownHeight <= window.getBottom()
        val dropdownTop = if (fitsBelow) below else selectorButton.getTop() - gap - dropdownHeight
        val dropdown = UIContainer().constrain {
            x = selectorButton.getLeft().pixels()
            y = dropdownTop.pixels()
            width = buttonWidth.gpx()
            height = dropdownHeight.pixels()
        } childOf window
        BorderedPanel(5f, Theme.control()).constrain {
            x = (-1).pixels()
            y = (-1).pixels()
            width = 100.percent() + 2.pixels()
            height = 100.percent() + 2.pixels()
        } childOf dropdown

        setting.options.forEachIndexed { index, option ->
            val optionContainer = UIContainer().constrain {
                y = (index * rowHeight).pixels()
                width = 100.percent()
                height = rowHeight.pixels()
            } childOf dropdown

            val isActive = option == setting.getCurrentValue()
            val optionBackground = UIRoundedRectangle(4f).constrain {
                width = 100.percent()
                height = 100.percent()
            }.setColor(if (isActive) Theme.cardActive() else Theme.control()) childOf optionContainer

            GuiText(option.displayName).constrain {
                x = CenterConstraint()
                y = CenterConstraint()
                textScale = 1.textScale()
            }.setColor(if (isActive) Theme.accent() else Theme.textPrimary()) childOf optionContainer

            optionContainer.onMouseEnter {
                if (option != setting.getCurrentValue()) optionBackground.colorTo(Theme.toggleOff())
            }
            optionContainer.onMouseLeave {
                if (option != setting.getCurrentValue()) optionBackground.colorTo(Theme.control())
            }
            optionContainer.onMouseClick { event ->
                event.stopPropagation()
                setting.updateValue(option)
                selectorText.setText(option.displayName)
                onUpdate?.invoke()
                closeDropdown()
            }
        }

        if (!windowListenerAdded) {
            window.onMouseClick { closeDropdown() }
            windowListenerAdded = true
        }

        dropdownContainer = dropdown
        dropdownOpen = true
    }

    private fun closeDropdown() {
        dropdownContainer?.let { it.parent.removeChild(it) }
        dropdownContainer = null
        dropdownOpen = false
    }
}