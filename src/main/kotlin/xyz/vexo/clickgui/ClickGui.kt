package xyz.vexo.clickgui

import gg.essential.elementa.ElementaVersion
import gg.essential.elementa.UIComponent
import gg.essential.elementa.WindowScreen
import gg.essential.elementa.components.UIBlock
import gg.essential.elementa.components.UIContainer
import gg.essential.elementa.components.UIRoundedRectangle
import gg.essential.elementa.constraints.CenterConstraint
import gg.essential.elementa.constraints.FillConstraint
import gg.essential.elementa.constraints.SiblingConstraint
import gg.essential.elementa.dsl.*
import gg.essential.universal.UKeyboard
import xyz.vexo.Vexo.mc
import xyz.vexo.clickgui.components.Tooltip
import xyz.vexo.clickgui.components.panels.CategoryPanel
import xyz.vexo.clickgui.components.panels.CategoryPanel.Nav
import xyz.vexo.clickgui.components.panels.GuiSettingsOverlay
import xyz.vexo.clickgui.components.panels.HeaderPanel
import xyz.vexo.clickgui.components.panels.ModulePanel
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.clickgui.theme.Theme.withAlpha
import xyz.vexo.clickgui.theme.colorTo
import xyz.vexo.clickgui.theme.yTo
import xyz.vexo.config.ConfigManager
import xyz.vexo.config.impl.KeybindSetting
import xyz.vexo.features.Category
import xyz.vexo.utils.runAfterClientTicks

class ClickGui : WindowScreen(ElementaVersion.V10) {

    val activeKeybindSettings = mutableListOf<KeybindSetting>()

    private var currentSearch = ""

    private var builtSize = emptyList<Float>()
    private lateinit var scrim: UIComponent
    private lateinit var frame: UIContainer
    private lateinit var headerPanel: HeaderPanel
    private lateinit var categoryPanel: CategoryPanel
    private lateinit var modulePanel: ModulePanel

    init {
        setupUI()
        if (GuiPrefs.animations) playOpenAnimation()

        window.onKeyType { _, keyCode ->
            if (activeKeybindSettings.any { it.listening }) return@onKeyType
            if (keyCode == UKeyboard.KEY_ESCAPE) {
                mc.execute { runAfterClientTicks(1) { displayScreen(null) } }
            }
        }
    }

    private fun setupUI() {
        useClickGuiScale()
        builtSize = currentSize()
        scrim = UIBlock(Theme.overlayScrim()).constrain {
            width = 100.percent()
            height = 100.percent()
        } childOf window

        frame = UIContainer().constrain {
            x = CenterConstraint()
            y = CenterConstraint()
            width = clickGuiWidth.pixels()
            height = clickGuiHeight.pixels()
        } childOf window
        frame.onMouseClick { releaseWindowFocus() }

        addWindowBackground(frame)
        val layout = UIContainer().constrain {
            width = 100.percent()
            height = 100.percent()
        } childOf frame

        headerPanel = HeaderPanel(::onSearchTextChanged, ::openGuiSettings).also { it childOf layout }

        val content = UIContainer().constrain {
            y = SiblingConstraint()
            width = 100.percent()
            height = FillConstraint()
        } childOf layout

        categoryPanel = CategoryPanel(::onNavSelected).also { it childOf content }
        modulePanel = ModulePanel(activeKeybindSettings).also { it childOf content }

        showCurrentModules()
        Tooltip.attach(window)
    }

    private fun playOpenAnimation() {
        scrim.setColor(Theme.overlayScrim().withAlpha(0))
        scrim.colorTo(Theme.overlayScrim(), 0.25f)
        frame.setY(CenterConstraint() + 10.gpx())
        frame.yTo(CenterConstraint(), 0.25f)
    }

    override fun initScreen(width: Int, height: Int) {
        super.initScreen(width, height)
        useClickGuiScale()
        if (currentSize() != builtSize) rebuildForNewWindowSize()
    }

    private fun currentSize() = listOf(clickGuiWidth, clickGuiHeight, guiScale)

    private fun rebuildForNewWindowSize() {
        val openModule = modulePanel.openModule
        window.clearChildren()
        setupUI()
        modulePanel.reopenAfterNextDisplay(openModule)
        if (currentSearch.isNotEmpty()) headerPanel.restoreSearch(currentSearch)
    }

    private fun addWindowBackground(frame: UIContainer) {
        addBackgroundLayer(frame, 1f, Theme.windowBorder())
        addBackgroundLayer(frame, 0f, Theme.window())
    }

    private fun addBackgroundLayer(frame: UIContainer, spread: Float, color: java.awt.Color) {
        UIRoundedRectangle(WINDOW_RADIUS + spread).constrain {
            x = (-spread).pixels()
            y = (-spread).pixels()
            width = 100.percent() + (2 * spread).pixels()
            height = 100.percent() + (2 * spread).pixels()
        }.setColor(color) childOf frame
    }

    private fun onNavSelected(nav: Nav) {
        lastNav = nav
        currentSearch = ""
        headerPanel.clearSearch()
        showCurrentModules()
    }

    private fun onSearchTextChanged(text: String) {
        if (text == currentSearch) return
        currentSearch = text
        showCurrentModules()
    }

    private fun showCurrentModules() {
        if (currentSearch.isEmpty()) {
            categoryPanel.select(lastNav)
            modulePanel.showNav(lastNav)
        } else {
            categoryPanel.select(null)
            modulePanel.search(currentSearch)
        }
    }

    private fun openGuiSettings() {
        GuiSettingsOverlay(onApply = {
            mc.execute { runAfterClientTicks(1) { displayScreen(ClickGui()) } }
        }) childOf window
    }

    override fun shouldCloseOnEsc(): Boolean = false

    override fun isPauseScreen(): Boolean = false

    override fun onScreenClose() {
        Tooltip.detach()
        ConfigManager.save()
    }

    private companion object {
        const val WINDOW_RADIUS = 6f
        var lastNav: Nav = Nav.Cat(Category.entries.first())
    }
}
