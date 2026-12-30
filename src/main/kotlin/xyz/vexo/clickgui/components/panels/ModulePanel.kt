package xyz.vexo.clickgui.components.panels

import xyz.vexo.clickgui.GuiPrefs
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.features.Module
import xyz.vexo.features.ModuleManager
import xyz.vexo.ui.Element
import xyz.vexo.ui.ScrollArea
import xyz.vexo.ui.Size
import xyz.vexo.ui.Text
import xyz.vexo.ui.insets
import xyz.vexo.ui.stack

class ModulePanel : Element() {

    init {
        width = Size.Fill
        height = Size.Fill
    }

    fun showNav(nav: CategoryPanel.Nav) = when (nav) {
        is CategoryPanel.Nav.Cat ->
            showModules(ModuleManager.getModulesByCategory(nav.category), "No modules in this category")

        CategoryPanel.Nav.Favorites ->
            showModules(ModuleManager.getAllModules(), "Click the star on a module to add it here") { GuiPrefs.isFavorite(it.name) }

        CategoryPanel.Nav.Active ->
            showModules(ModuleManager.getEnabledModules(), "No modules are currently enabled")
    }

    fun showSettings(module: Module, onBack: () -> Unit) = show(ModuleSettingsView(module, onBack))

    fun search(text: String) = showModules(
        ModuleManager.getAllModules().filter {
            it.name.contains(text, ignoreCase = true) || it.description.contains(text, ignoreCase = true)
        },
        "No modules found for \"$text\"",
        text
    )

    private fun showModules(
        modules: Collection<Module>,
        emptyMessage: String,
        searchText: String = "",
        isShown: (Module) -> Boolean = { true }
    ) {
        val list = stack {
            width = Size.Fill
            height = Size.Fill
            padding = insets(vertical = 8)
        }
        list.add(Text(emptyMessage, color = Theme::textMuted).apply { visible = { modules.none(isShown) } })
        list.add(ScrollArea().apply {
            padding = insets(horizontal = 12)
            gap = 3f
            modules.forEach { module ->
                +ModuleCard(module, searchText) { showSettings(module, onBack = { show(list) }) }
                    .apply { visible = { isShown(module) } }
            }
        })
        show(list)
    }

    private fun show(content: Element) {
        clear()
        add(content)
    }
}
