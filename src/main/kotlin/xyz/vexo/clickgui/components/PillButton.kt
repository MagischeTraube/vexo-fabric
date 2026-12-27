package xyz.vexo.clickgui.components

import gg.essential.elementa.components.UIContainer
import gg.essential.elementa.components.UIRoundedRectangle
import gg.essential.elementa.constraints.CenterConstraint
import gg.essential.elementa.dsl.*
import xyz.vexo.clickgui.theme.GuiFont
import xyz.vexo.clickgui.gpx
import xyz.vexo.clickgui.textScale
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.clickgui.theme.colorTo

class PillButton(label: String, onClick: () -> Unit) : UIContainer() {

    init {
        constrain {
            width = (label.width(fontProvider = GuiFont.regular) + 2 * PADDING).coerceAtLeast(MIN_WIDTH).gpx()
            height = 20.gpx()
        }

        val background = UIRoundedRectangle(4f).constrain {
            width = 100.percent()
            height = 100.percent()
        }.setColor(Theme.control()) childOf this

        GuiText(label).constrain {
            x = CenterConstraint()
            y = CenterConstraint()
            textScale = 1.textScale()
        }.setColor(Theme.textPrimary()) childOf this

        onMouseEnter { background.colorTo(Theme.accent()) }
        onMouseLeave { background.colorTo(Theme.control()) }
        onMouseClick { event ->
            event.stopPropagation()
            onClick()
        }
    }

    private companion object {
        const val PADDING = 10f
        const val MIN_WIDTH = 56f
    }
}
