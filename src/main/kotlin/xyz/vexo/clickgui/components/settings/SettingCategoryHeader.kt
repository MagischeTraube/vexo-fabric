package xyz.vexo.clickgui.components.settings

import gg.essential.elementa.components.UIContainer
import gg.essential.elementa.components.UIRoundedRectangle
import gg.essential.elementa.constraints.CenterConstraint
import gg.essential.elementa.dsl.*
import xyz.vexo.clickgui.components.GuiText
import xyz.vexo.clickgui.gpx
import xyz.vexo.clickgui.textScale
import xyz.vexo.clickgui.theme.GuiFont
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.clickgui.theme.colorTo
import xyz.vexo.config.SettingCategory

class SettingCategoryHeader(category: SettingCategory, onToggled: () -> Unit) : UIContainer() {

    init {
        constrain {
            width = 100.percent()
            height = 28.gpx()
        }

        val indent = (category.path.size - 1) * INDENT
        val background = UIRoundedRectangle(4f).constrain {
            x = (12f + indent).gpx()
            y = 4.gpx()
            width = 100.percent() - (24f + indent).gpx()
            height = 20.gpx()
        }.setColor(Theme.settingCategory()) childOf this

        GuiText(if (category.expanded) "▼" else "▶").constrain {
            x = (18f + indent).gpx()
            y = CenterConstraint()
            textScale = 0.8f.textScale()
        }.setColor(Theme.accentText()) childOf this

        GuiText(category.name, GuiFont.bold).constrain {
            x = (32f + indent).gpx()
            y = CenterConstraint()
            textScale = 1.textScale()
        }.setColor(Theme.accentText()) childOf this

        onMouseEnter { background.colorTo(Theme.settingCategoryHover()) }
        onMouseLeave { background.colorTo(Theme.settingCategory()) }
        onMouseClick {
            category.expanded = !category.expanded
            onToggled()
        }
    }

    companion object {
        const val INDENT = 12f
    }
}
