package xyz.vexo.clickgui.components.panels

import gg.essential.elementa.components.UIContainer
import gg.essential.elementa.components.Window
import gg.essential.elementa.constraints.CenterConstraint
import gg.essential.elementa.constraints.FillConstraint
import gg.essential.elementa.constraints.SiblingConstraint
import gg.essential.elementa.dsl.*
import xyz.vexo.clickgui.components.GuiText
import xyz.vexo.clickgui.GuiPrefs
import xyz.vexo.clickgui.components.SlimScrollArea
import xyz.vexo.clickgui.components.Tooltip
import xyz.vexo.clickgui.gpx
import xyz.vexo.clickgui.textScale
import xyz.vexo.clickgui.gsib
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.config.impl.KeybindSetting
import xyz.vexo.features.Module
import xyz.vexo.features.ModuleManager

class ModulePanel(
    private val activeKeybindSettings: MutableList<KeybindSetting>
) : UIContainer() {

    private var settingsView: ModuleSettingsView? = null
    private var moduleToReopen: Module? = null

    val openModule: Module? get() = settingsView?.module

    init {
        constrain {
            x = SiblingConstraint()
            width = FillConstraint()
            height = 100.percent()
        }
    }

    fun reopenAfterNextDisplay(module: Module?) {
        moduleToReopen = module
    }

    fun showNav(nav: CategoryPanel.Nav) = when (nav) {
        is CategoryPanel.Nav.Cat ->
            display("No modules in this category") { ModuleManager.getModulesByCategory(nav.category) }

        CategoryPanel.Nav.Favorites -> showFavorites()

        CategoryPanel.Nav.Active ->
            display("No modules are currently enabled") { ModuleManager.getEnabledModules() }
    }

    fun search(text: String) = display("No modules found for \"$text\"", text) {
        ModuleManager.getAllModules().filter {
            it.name.contains(text, ignoreCase = true) || it.description.contains(text, ignoreCase = true)
        }
    }

    private fun showFavorites() {
        display(
            "Click the star on a module to add it here",
            onFavoriteChanged = { showFavorites() }
        ) { ModuleManager.getAllModules().filter { GuiPrefs.isFavorite(it.name) } }
    }

    private fun display(
        emptyMessage: String,
        searchText: String = "",
        onFavoriteChanged: () -> Unit = {},
        findModules: () -> List<Module>
    ) = Window.enqueueRenderOperation {
        val modules = findModules()
        val list = UIContainer().constrain {
            width = 100.percent()
            height = 100.percent()
        }

        var openSettings: (Module) -> Unit = {}
        if (modules.isEmpty()) {
            GuiText(emptyMessage).constrain {
                x = CenterConstraint()
                y = CenterConstraint()
                textScale = 1.textScale()
            }.setColor(Theme.textMuted()) childOf list
        } else {
            openSettings = addModules(list, modules, searchText, onFavoriteChanged)
        }
        replaceContent(list)
        moduleToReopen?.let(openSettings)
        moduleToReopen = null
    }

    private fun addModules(
        list: UIContainer,
        modules: List<Module>,
        searchText: String,
        onFavoriteChanged: () -> Unit
    ): (Module) -> Unit {
        val scrollArea = SlimScrollArea(SIDE_PADDING).constrain {
            y = VERTICAL_PADDING.gpx()
            width = 100.percent()
            height = 100.percent() - (2 * VERTICAL_PADDING).gpx()
        } childOf list

        fun openSettingsOf(card: ModuleCard, module: Module) = openSettings(module) {
            card.refresh()
            onFavoriteChanged()
            replaceContent(list)
        }

        val cards = modules.associateWith { module ->
            ModuleCard(
                module,
                searchText,
                onOpenSettings = { card -> openSettingsOf(card, module) },
                onFavoriteChanged = onFavoriteChanged
            ).constrain { y = gsib(3f) } childOf scrollArea.content
        }
        return { module -> cards[module]?.let { openSettingsOf(it, module) } }
    }

    private fun openSettings(module: Module, onBack: () -> Unit) = Window.enqueueRenderOperation {
        val view = ModuleSettingsView(module, activeKeybindSettings) { Window.enqueueRenderOperation(onBack) }
        replaceContent(view)
        settingsView = view
    }

    private fun replaceContent(content: UIContainer) {
        Tooltip.hide()
        settingsView?.releaseKeybinds()
        settingsView = null
        clearChildren()
        content childOf this
    }

    private companion object {
        const val SIDE_PADDING = 12f
        const val VERTICAL_PADDING = 8f
    }
}
