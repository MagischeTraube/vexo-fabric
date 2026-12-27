package xyz.vexo.clickgui.components.panels

import gg.essential.elementa.components.UIContainer
import gg.essential.elementa.constraints.CenterConstraint
import gg.essential.elementa.dsl.*
import xyz.vexo.clickgui.components.GuiText
import xyz.vexo.clickgui.GuiPrefs
import xyz.vexo.clickgui.gpx
import xyz.vexo.clickgui.textScale
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.features.Module

class FavoriteStar(private val module: Module, onChanged: () -> Unit) : UIContainer() {

    private val star = GuiText()

    init {
        constrain {
            width = 24.gpx()
            height = 24.gpx()
        }

        star.constrain {
            x = CenterConstraint()
            y = CenterConstraint()
            textScale = 1.6f.textScale()
        } childOf this
        refresh()

        onMouseClick { event ->
            event.stopPropagation()
            GuiPrefs.toggleFavorite(module.name)
            refresh()
            onChanged()
        }
    }

    fun refresh() {
        val favorite = GuiPrefs.isFavorite(module.name)
        star.setText(if (favorite) "★" else "☆")
        star.setColor(if (favorite) Theme.star() else Theme.textMuted())
    }
}
