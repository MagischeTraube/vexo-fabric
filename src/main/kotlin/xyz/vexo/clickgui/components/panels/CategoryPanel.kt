package xyz.vexo.clickgui.components.panels

import com.mojang.blaze3d.Blaze3D
import java.net.URI
import xyz.vexo.Vexo.mc
import xyz.vexo.clickgui.components.accentButton
import xyz.vexo.clickgui.components.divider
import xyz.vexo.clickgui.components.navButton
import xyz.vexo.features.Category
import xyz.vexo.hud.MoveActiveHudsGui
import xyz.vexo.ui.Direction
import xyz.vexo.ui.Element
import xyz.vexo.ui.ScrollArea
import xyz.vexo.ui.Size
import xyz.vexo.ui.column
import xyz.vexo.ui.insets
import xyz.vexo.ui.stack
import xyz.vexo.ui.units
import xyz.vexo.utils.logError

class CategoryPanel(
    private val selected: () -> Nav?,
    private val onSelect: (Nav) -> Unit
) : Element(Direction.ROW) {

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

    init {
        width = 122.units
        height = Size.Fill
        +column {
            width = Size.Fill
            height = Size.Fill
            padding = insets(8, 8)
            gap = GAP
            +ScrollArea(showBar = false).apply {
                gap = GAP
                +createNavButton(Nav.Favorites)
                +createNavButton(Nav.Active)
                +stack {
                    width = Size.Fill
                    height = 7.units
                    +divider()
                }
                Category.entries.forEach { +createNavButton(Nav.Cat(it)) }
            }
            +stack { height = 2.units }
            +accentButton("Move HUD") { mc.gui.setScreen(MoveActiveHudsGui()) }
            +accentButton("Discord", ::openDiscord)
        }
        +divider().apply {
            width = 1.units
            height = Size.Fill
        }
    }

    private fun createNavButton(nav: Nav) = navButton(nav.label, { selected() == nav }) { onSelect(nav) }

    private fun openDiscord() {
        try {
            Blaze3D.openUri(URI("https://discord.gg/wfW3aEEpVA"))
        } catch (e: Exception) {
            logError(e, this)
        }
    }

    private companion object {
        const val GAP = 3f
    }
}
