package xyz.vexo.clickgui.components.panels

import com.mojang.blaze3d.Blaze3D
import gg.essential.elementa.UIComponent
import gg.essential.elementa.components.ScrollComponent
import gg.essential.elementa.components.UIBlock
import gg.essential.elementa.components.UIContainer
import gg.essential.elementa.components.UIRoundedRectangle
import gg.essential.elementa.constraints.CenterConstraint
import gg.essential.elementa.dsl.*
import gg.essential.universal.UScreen
import xyz.vexo.clickgui.components.GuiText
import xyz.vexo.Vexo.mc
import xyz.vexo.clickgui.gpx
import xyz.vexo.clickgui.textScale
import xyz.vexo.clickgui.gsib
import xyz.vexo.clickgui.theme.GuiFont
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.clickgui.theme.colorTo
import xyz.vexo.features.Category
import xyz.vexo.hud.MoveActiveHudsGui
import xyz.vexo.utils.logError
import java.awt.Color
import java.net.URI

class CategoryPanel(
    private val onNavClick: (Nav) -> Unit
) : UIContainer() {

    sealed interface Nav {
        val label: String

        data class Cat(val category: Category) : Nav {
            override val label = category.displayName
        }

        data object Favorites : Nav {
            override val label = "Favorites"
        }

        data object Active : Nav {
            override val label = "Active"
        }
    }

    private class Button(val background: UIComponent, val label: UIComponent)

    private val buttons = mutableMapOf<Nav, Button>()
    private var selected: Nav? = null

    init {
        constrain {
            width = WIDTH.gpx()
            height = 100.percent()
        }

        UIBlock(Theme.divider()).constrain {
            x = 0.pixels(true)
            width = 1.pixel()
            height = 100.percent()
        } childOf this

        val navigation = ScrollComponent("", innerPadding = 0f).constrain {
            x = MARGIN.gpx()
            y = MARGIN.gpx()
            width = 100.percent() - (2 * MARGIN).gpx()
            height = 100.percent() - (FOOTER_HEIGHT + MARGIN).gpx()
        } childOf this

        createNavButton(Nav.Favorites) childOf navigation
        createNavButton(Nav.Active) childOf navigation
        createSeparator() childOf navigation
        Category.entries.forEach { createNavButton(Nav.Cat(it)) childOf navigation }

        createFooterButton("Move HUD") {
            mc.execute { UScreen.displayScreen(MoveActiveHudsGui()) }
        }.constrain { y = (MARGIN + BUTTON_HEIGHT + GAP).gpx(true) } childOf this
        createFooterButton("Discord", ::openDiscord).constrain { y = MARGIN.gpx(true) } childOf this
    }

    fun select(nav: Nav?) {
        selected?.let { buttons[it] }?.apply {
            background.colorTo(Theme.navButton())
            label.colorTo(Theme.textPrimary())
        }
        selected = nav
        nav?.let { buttons[it] }?.apply {
            background.colorTo(Theme.navButtonSelected())
            label.colorTo(Theme.accentText())
        }
    }

    private fun createNavButton(nav: Nav): UIComponent {
        val button = UIContainer().constrain {
            y = gsib(GAP)
            width = 100.percent()
            height = BUTTON_HEIGHT.gpx()
        }
        val background = addBackground(button, Theme.navButton())
        val label = GuiText(nav.label).constrain {
            x = 10.gpx()
            y = CenterConstraint()
            textScale = 1.textScale()
        }.setColor(Theme.textPrimary()) childOf button
        buttons[nav] = Button(background, label)

        button.onMouseEnter { if (selected != nav) background.colorTo(Theme.navButtonHover()) }
        button.onMouseLeave { if (selected != nav) background.colorTo(Theme.navButton()) }
        button.onMouseClick { onNavClick(nav) }
        return button
    }

    private fun createFooterButton(text: String, onClick: () -> Unit): UIComponent {
        val button = UIContainer().constrain {
            x = MARGIN.gpx()
            width = 100.percent() - (2 * MARGIN).gpx()
            height = BUTTON_HEIGHT.gpx()
        }
        val background = addBackground(button, Theme.accent())
        GuiText(text, GuiFont.bold).constrain {
            x = CenterConstraint()
            y = CenterConstraint()
            textScale = 1.textScale()
        }.setColor(Theme.textOnAccent()) childOf button

        button.onMouseEnter { background.colorTo(Theme.accentHover()) }
        button.onMouseLeave { background.colorTo(Theme.accent()) }
        button.onMouseClick { onClick() }
        return button
    }

    private fun addBackground(button: UIComponent, color: Color): UIComponent = UIRoundedRectangle(4f).constrain {
        width = 100.percent()
        height = 100.percent()
    }.setColor(color) childOf button

    private fun createSeparator(): UIComponent = UIContainer().constrain {
        y = gsib()
        width = 100.percent()
        height = 9.gpx()
    }.apply {
        UIBlock(Theme.divider()).constrain {
            y = CenterConstraint()
            width = 100.percent()
            height = 1.pixel()
        } childOf this
    }

    private fun openDiscord() {
        try {
            Blaze3D.openUri(URI("https://discord.gg/wfW3aEEpVA"))
        } catch (e: Exception) {
            logError(e, this)
        }
    }

    private companion object {
        const val WIDTH = 122f
        const val MARGIN = 8f
        const val GAP = 3f
        const val BUTTON_HEIGHT = 22f
        const val FOOTER_HEIGHT = 2 * BUTTON_HEIGHT + GAP + 2 * MARGIN
    }
}
