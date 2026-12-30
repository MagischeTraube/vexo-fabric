package xyz.vexo.clickgui

import xyz.vexo.Vexo.mc
import xyz.vexo.clickgui.components.panels.CategoryPanel
import xyz.vexo.clickgui.components.panels.CategoryPanel.Nav
import xyz.vexo.clickgui.components.panels.GuiSettingsOverlay
import xyz.vexo.clickgui.components.panels.HeaderPanel
import xyz.vexo.clickgui.components.panels.ModulePanel
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.clickgui.theme.Theme.withAlpha
import xyz.vexo.config.ConfigManager
import xyz.vexo.features.Category
import xyz.vexo.features.Module
import xyz.vexo.hud.MoveActiveHudsGui
import xyz.vexo.ui.Insets
import xyz.vexo.ui.Size
import xyz.vexo.ui.SmoothFloat
import xyz.vexo.ui.UiScreen
import xyz.vexo.ui.column
import xyz.vexo.ui.row
import xyz.vexo.ui.stack
import xyz.vexo.ui.units

/** @param hudModule Opens the settings of this module and returns to the HUD editor when closed. */
class ClickGui(private val hudModule: Module? = null) : UiScreen("Vexo") {
    override val scale get() = clickGuiScale()

    private val header = HeaderPanel(::onSearchChanged, ::openGuiSettings)
    private val modulePanel = ModulePanel()
    private val categoryPanel = CategoryPanel({ lastNav.takeIf { header.searchText.isEmpty() } }, ::onNavSelected)

    private val frame = column {
        background(6, Theme::windowBorder, Theme::window)
        onClick = {}
        +header
        +row {
            width = Size.Fill
            height = Size.Fill
            +categoryPanel
            +modulePanel
        }
    }

    private val openProgress = SmoothFloat(initial = 0f) { 1f }
    private val frameHolder = stack {
        width = Size.Fill
        height = Size.Fill
        background { Theme.overlayScrim().run { withAlpha((alpha * openProgress.get()).toInt()) } }
        +frame
    }

    init {
        root.add(frameHolder)
        if (hudModule == null) {
            modulePanel.showNav(lastNav)
        } else {
            lastNav = Nav.Cat(hudModule.category)
            modulePanel.showSettings(hudModule, onBack = { modulePanel.showNav(lastNav) })
        }
    }

    override fun beforeLayout() {
        frame.width = (clickGuiWidth / scale).units
        frame.height = (clickGuiHeight / scale).units
        frameHolder.padding = Insets(top = OPEN_SLIDE_DISTANCE * (1 - openProgress.get()))
    }

    private fun onNavSelected(nav: Nav) {
        lastNav = nav
        header.clearSearch()
        modulePanel.showNav(nav)
    }

    private fun onSearchChanged(text: String) =
        if (text.isEmpty()) modulePanel.showNav(lastNav) else modulePanel.search(text)

    private fun openGuiSettings() = root.add(GuiSettingsOverlay(onClose = { root.remove(it) }))

    override fun onClose() = if (hudModule == null) super.onClose() else mc.gui.setScreen(MoveActiveHudsGui())

    override fun removed() {
        super.removed()
        ConfigManager.save()
        GuiPrefs.save()
    }

    private companion object {
        const val OPEN_SLIDE_DISTANCE = 20f
        var lastNav: Nav = Nav.Cat(Category.entries.first())
    }
}
