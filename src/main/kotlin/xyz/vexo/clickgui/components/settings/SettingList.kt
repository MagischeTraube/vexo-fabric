package xyz.vexo.clickgui.components.settings

import xyz.vexo.clickgui.components.divider
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.config.Setting
import xyz.vexo.config.SettingCategory
import xyz.vexo.ui.Direction
import xyz.vexo.ui.Element
import xyz.vexo.ui.Insets
import xyz.vexo.ui.Size
import xyz.vexo.ui.SmoothFont
import xyz.vexo.ui.Text
import xyz.vexo.ui.insets
import xyz.vexo.ui.row
import xyz.vexo.ui.stack
import xyz.vexo.ui.units

/** The settings that belong directly to [category], followed by its subcategories. */
class SettingList(settings: List<Setting<*>>, category: SettingCategory? = null) : Element(Direction.COLUMN) {

    init {
        width = Size.Fill

        val ownSettings = settings.filter { it.category == category }
        ownSettings.forEachIndexed { index, setting ->
            val settingsAbove = ownSettings.take(index)
            +divider().apply {
                visible = { setting.shouldShowInGui() && settingsAbove.any { it.shouldShowInGui() } }
            }
            +createSettingRow(setting).apply { visible = setting::shouldShowInGui }
        }

        settings
            .mapNotNull { setting -> setting.category?.path?.firstOrNull { it.parent == category } }
            .distinct()
            .forEach { addSubcategory(it, settings) }
    }

    private fun addSubcategory(subcategory: SettingCategory, settings: List<Setting<*>>) {
        val contained = settings.filter { subcategory in it.category?.path.orEmpty() }
        val hasContent = { contained.any { it.shouldShowInGui() } }
        +createHeader(subcategory).apply { visible = hasContent }
        +SettingList(contained, subcategory).apply {
            padding = Insets(left = INDENT)
            visible = { subcategory.expanded && hasContent() }
        }
    }

    private fun createHeader(category: SettingCategory) = stack {
        width = Size.Fill
        padding = insets(vertical = 4)
        onClick = { category.expanded = !category.expanded }
        +row {
            width = Size.Fill
            height = 20.units
            padding = insets(horizontal = 6)
            background(4) { if (hovered) Theme.settingCategoryHover() else Theme.settingCategory() }
            +Text(0.8f, color = Theme::accentText) { if (category.expanded) "▼" else "▶" }.apply { width = 14.units }
            +Text(category.name, font = SmoothFont.BOLD, color = Theme::accentText)
        }
    }

    private companion object {
        const val INDENT = 12f
    }
}
