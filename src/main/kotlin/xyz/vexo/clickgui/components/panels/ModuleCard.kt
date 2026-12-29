package xyz.vexo.clickgui.components.panels

import com.mojang.blaze3d.platform.InputConstants
import xyz.vexo.clickgui.GuiPrefs
import xyz.vexo.clickgui.components.ToggleSwitch
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.config.ConfigManager
import xyz.vexo.features.Module
import xyz.vexo.ui.Direction
import xyz.vexo.ui.Element
import xyz.vexo.ui.Insets
import xyz.vexo.ui.Size
import xyz.vexo.ui.Text
import xyz.vexo.ui.row
import xyz.vexo.ui.stack
import xyz.vexo.ui.units

class ModuleCard(
    private val module: Module,
    private val searchText: String,
    private val onOpenSettings: () -> Unit
) : Element(Direction.ROW) {

    private var shownHighlightMode: Boolean? = null

    init {
        width = Size.Fill
        height = 30.units
        padding = Insets(left = 12f, right = 6f)
        gap = 4f
        tooltip = module.description

        val hasSettings = ConfigManager.getSettingsFromModule(module).any { it.visible }
        onClick = { button ->
            when (button) {
                InputConstants.MOUSE_BUTTON_LEFT -> module.toggle()
                InputConstants.MOUSE_BUTTON_RIGHT -> if (hasSettings) onOpenSettings()
            }
        }

        +createName()
        +FavoriteStar(module)
        +ToggleSwitch(module::enabled).apply { visible = { !GuiPrefs.highlightRows } }
        +createArrow(hasSettings)
    }

    override fun layoutChildren(left: Float, top: Float, width: Float, height: Float) {
        if (shownHighlightMode != GuiPrefs.highlightRows) applyBackground()
        super.layoutChildren(left, top, width, height)
    }

    /** A new background starts at its color, so only toggling the module fades and switching the mode does not. */
    private fun applyBackground() {
        shownHighlightMode = GuiPrefs.highlightRows
        background(4) {
            when {
                GuiPrefs.highlightRows && module.enabled -> Theme.cardActive()
                hovered -> Theme.moduleRowHover()
                else -> Theme.moduleRow()
            }
        }
    }

    private fun createName() = row {
        width = Size.Fill
        height = Size.Fill
        clip = true

        val name = module.name
        val matchStart = if (searchText.isEmpty()) -1 else name.indexOf(searchText, ignoreCase = true)
        if (matchStart < 0) {
            +Text(name)
        } else {
            val matchEnd = matchStart + searchText.length
            +Text(name.substring(0, matchStart))
            +Text(name.substring(matchStart, matchEnd), color = Theme::accent)
            +Text(name.substring(matchEnd))
        }
    }

    private fun createArrow(hasSettings: Boolean) = stack {
        width = 20.units
        height = Size.Fill
        if (hasSettings) {
            onClick = { onOpenSettings() }
            +Text("▶", color = { if (hovered) Theme.accent() else Theme.textMuted() })
        }
    }
}
