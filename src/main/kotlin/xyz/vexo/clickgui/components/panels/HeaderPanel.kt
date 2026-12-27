package xyz.vexo.clickgui.components.panels

import xyz.vexo.Vexo
import xyz.vexo.clickgui.components.divider
import xyz.vexo.clickgui.components.textField
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.ui.Direction
import xyz.vexo.ui.Element
import xyz.vexo.ui.Insets
import xyz.vexo.ui.Size
import xyz.vexo.ui.SmoothFont
import xyz.vexo.ui.Text
import xyz.vexo.ui.TextInput
import xyz.vexo.ui.column
import xyz.vexo.ui.row
import xyz.vexo.ui.stack
import xyz.vexo.ui.units

class HeaderPanel(onSearch: (String) -> Unit, private val onOpenSettings: () -> Unit) : Element(Direction.COLUMN) {
    private val searchInput = TextInput(placeholder = "Search...", onChange = onSearch)
    val searchText get() = searchInput.text

    init {
        width = Size.Fill
        height = 38.units
        +row {
            width = Size.Fill
            height = Size.Fill
            padding = Insets(left = 14f, right = 12f)
            gap = 6f
            +Text("VEXO", 2f, SmoothFont.BOLD, Theme::accent)
            +stack {
                width = Size.Fill
                padding = Insets(top = 5f)
                +Text("v${Vexo.version}", color = Theme::textMuted).apply { width = Size.Fill }
            }
            +textField(searchInput) {
                width = 170.units
                gap = 6f
                +Text(SmoothFont.SEARCH_ICON.toString(), 1.2f, color = Theme::textMuted)
            }
            +createSettingsButton()
        }
        +divider()
    }

    fun clearSearch() = searchInput.replaceText("")

    private fun createSettingsButton() = stack {
        width = 22.units
        height = 22.units
        background(4) { if (hovered) Theme.accent() else Theme.control() }
        onClick = { onOpenSettings() }
        +column {
            gap = 2.5f
            repeat(3) {
                +stack {
                    width = 10.units
                    height = 1.units
                    background(color = Theme::textPrimary)
                }
            }
        }
    }
}
