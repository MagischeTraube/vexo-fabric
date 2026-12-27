package xyz.vexo.clickgui.components.panels

import xyz.vexo.clickgui.components.ToggleSwitch
import xyz.vexo.clickgui.components.divider
import xyz.vexo.clickgui.components.settings.SettingList
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.config.ConfigManager
import xyz.vexo.features.Module
import xyz.vexo.ui.Direction
import xyz.vexo.ui.Element
import xyz.vexo.ui.Insets
import xyz.vexo.ui.ScrollArea
import xyz.vexo.ui.Size
import xyz.vexo.ui.SmoothFont
import xyz.vexo.ui.Text
import xyz.vexo.ui.WrappedText
import xyz.vexo.ui.column
import xyz.vexo.ui.insets
import xyz.vexo.ui.row
import xyz.vexo.ui.stack
import xyz.vexo.ui.units

class ModuleSettingsView(private val module: Module, private val onBack: () -> Unit) : Element(Direction.COLUMN) {

    init {
        width = Size.Fill
        height = Size.Fill
        padding = Insets(bottom = 8f)
        +column {
            width = Size.Fill
            padding = insets(horizontal = SIDE_PADDING)
            +createHeader()
            if (module.description.isNotEmpty()) {
                +WrappedText(module.description, Theme::textMuted).apply { width = Size.Fill }
            }
            +stack { height = 8.units }
            +divider()
        }
        +ScrollArea().apply {
            padding = Insets(left = SIDE_PADDING, top = 4f, right = SIDE_PADDING)
            +SettingList(ConfigManager.getSettingsFromModule(module))
        }
    }

    private fun createHeader() = row {
        width = Size.Fill
        height = 36.units
        gap = 4f
        +createBackButton()
        +stack { width = 2.units }
        +Text(module.name, font = SmoothFont.BOLD, color = Theme::accent).apply { width = Size.Fill }
        +FavoriteStar(module)
        +ToggleSwitch(module::enabled).apply { onClick = { module.toggle() } }
    }

    private fun createBackButton() = stack {
        width = 56.units
        height = 20.units
        background(4) { if (hovered) Theme.accent() else Theme.control() }
        onClick = { onBack() }
        +Text("◀ Back")
    }

    private companion object {
        const val SIDE_PADDING = 12f
    }
}
