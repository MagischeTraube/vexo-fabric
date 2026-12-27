package xyz.vexo.clickgui.components.panels

import gg.essential.elementa.UIComponent
import gg.essential.elementa.components.UIBlock
import gg.essential.elementa.components.UIContainer
import gg.essential.elementa.components.UIRoundedRectangle
import gg.essential.elementa.constraints.CenterConstraint
import gg.essential.elementa.dsl.*
import xyz.vexo.clickgui.components.GuiText
import xyz.vexo.clickgui.components.guiTextInput
import xyz.vexo.clickgui.theme.GuiFont
import xyz.vexo.Vexo
import xyz.vexo.clickgui.gpx
import xyz.vexo.clickgui.textScale
import xyz.vexo.clickgui.gsib
import xyz.vexo.clickgui.theme.SmoothFont
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.clickgui.theme.Theme.withAlpha
import xyz.vexo.clickgui.theme.colorTo

class HeaderPanel(
    private val onSearchUpdate: (String) -> Unit,
    private val onOpenSettings: () -> Unit
) : UIContainer() {

    private val searchInput = guiTextInput("Search...")

    init {
        constrain {
            width = 100.percent()
            height = HEIGHT.gpx()
        }

        GuiText("VEXO", GuiFont.bold).constrain {
            x = 14.gpx()
            y = CenterConstraint()
            textScale = 2.textScale()
        }.setColor(Theme.accent()) childOf this

        GuiText("v${Vexo.version}").constrain {
            x = gsib(6f)
            y = CenterConstraint() + 3.gpx()
            textScale = 1.textScale()
        }.setColor(Theme.textMuted()) childOf this

        createSettingsButton() childOf this
        createSearchBox() childOf this

        UIBlock(Theme.divider()).constrain {
            y = 0.pixels(true)
            width = 100.percent()
            height = 1.pixel()
        } childOf this
    }

    fun restoreSearch(text: String) {
        searchInput.setText(text)
        searchInput.setColor(Theme.textPrimary())
    }

    fun clearSearch() {
        if (searchInput.getText().isNotEmpty()) searchInput.setText("")
        searchInput.setColor(Theme.textMuted())
    }

    private fun createSettingsButton(): UIComponent {
        val button = UIContainer().constrain {
            x = 12.gpx(true)
            y = CenterConstraint()
            width = 22.gpx()
            height = 22.gpx()
        }

        val background = UIRoundedRectangle(4f).constrain {
            width = 100.percent()
            height = 100.percent()
        }.setColor(Theme.control()) childOf button

        listOf(7f, 10.5f, 14f).forEach { lineY ->
            UIBlock(Theme.textPrimary()).constrain {
                x = CenterConstraint()
                y = lineY.gpx()
                width = 10.gpx()
                height = 1.gpx()
            } childOf button
        }

        button.onMouseEnter { background.colorTo(Theme.accent()) }
        button.onMouseLeave { background.colorTo(Theme.control()) }
        button.onMouseClick {
            it.stopPropagation()
            onOpenSettings()
        }

        return button
    }

    private fun createSearchBox(): UIComponent {
        val container = UIContainer().constrain {
            x = 40.gpx(true)
            y = CenterConstraint()
            width = 170.gpx()
            height = 22.gpx()
        }

        val focusRing = UIRoundedRectangle(5f).constrain {
            x = (-1).pixels()
            y = (-1).pixels()
            width = 100.percent() + 2.pixels()
            height = 100.percent() + 2.pixels()
        }.setColor(Theme.accent().withAlpha(0)) childOf container

        UIRoundedRectangle(4f).constrain {
            width = 100.percent()
            height = 100.percent()
        }.setColor(Theme.control()) childOf container

        GuiText(SmoothFont.SEARCH_ICON.toString()).constrain {
            x = 8.gpx()
            y = CenterConstraint()
            textScale = 1.2f.textScale()
        }.setColor(Theme.textMuted()) childOf container

        searchInput.constrain {
            x = 24.gpx()
            y = CenterConstraint() + 1.gpx()
            width = 100.percent() - 32.gpx()
            height = 10.gpx()
        }.setTextScale(1.textScale())
        searchInput.setColor(Theme.textMuted())
        searchInput childOf container

        container.onMouseClick {
            searchInput.grabWindowFocus()
            it.stopPropagation()
        }

        searchInput.onFocus {
            focusRing.colorTo(Theme.glow(200))
            searchInput.setColor(Theme.textPrimary())
        }
        searchInput.onFocusLost {
            focusRing.colorTo(Theme.accent().withAlpha(0))
            if (searchInput.getText().isEmpty()) searchInput.setColor(Theme.textMuted())
        }
        searchInput.onUpdate { onSearchUpdate(it) }

        return container
    }

    companion object {
        const val HEIGHT = 38f
    }
}
