package xyz.vexo.clickgui.components.panels

import xyz.vexo.clickgui.GuiPrefs
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.features.Module
import xyz.vexo.ui.Element
import xyz.vexo.ui.Text
import xyz.vexo.ui.units

class FavoriteStar(module: Module) : Element() {
    private val isFavorite = { GuiPrefs.isFavorite(module.name) }

    init {
        width = 24.units
        height = 24.units
        onClick = { GuiPrefs.toggleFavorite(module.name) }
        +Text(1.6f, color = { if (isFavorite()) Theme.star() else Theme.textMuted() }) { if (isFavorite()) "★" else "☆" }
    }
}
