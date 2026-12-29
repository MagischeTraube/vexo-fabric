package xyz.vexo.features.impl.chat.rules

import xyz.vexo.clickgui.components.ToggleSwitch
import xyz.vexo.clickgui.components.button
import xyz.vexo.clickgui.components.divider
import xyz.vexo.clickgui.components.settings.createSettingRow
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.features.impl.chat.filter.ChatFilter
import xyz.vexo.ui.Direction
import xyz.vexo.ui.Element
import xyz.vexo.ui.Insets
import xyz.vexo.ui.ScrollArea
import xyz.vexo.ui.Size
import xyz.vexo.ui.Text
import xyz.vexo.ui.WrappedText
import xyz.vexo.ui.column
import xyz.vexo.ui.insets
import xyz.vexo.ui.row
import xyz.vexo.ui.units

fun builtInList(onOpen: (BuiltInCategory) -> Unit) = ScrollArea().apply {
    padding = Insets(right = 10f)
    gap = 3f
    +row {
        width = Size.Fill
        height = 26.units
        +Text("Chat Filter enabled").apply { width = Size.Fill }
        +ToggleSwitch { ChatFilter.enabled }.apply { onClick = { ChatFilter.toggle() } }
    }
    BuiltInRules.categories.forEach { category ->
        +row {
            width = Size.Fill
            height = 26.units
            padding = insets(horizontal = 8)
            background(4) { if (hovered) Theme.moduleRowHover() else Theme.moduleRow() }
            onClick = { onOpen(category) }
            +Text(category.name).apply { width = Size.Fill }
            +Text("Edit >", color = Theme::textMuted)
        }
    }
}

class BuiltInCategoryView(
    category: BuiltInCategory,
    onChange: (Regex) -> Unit,
    onBack: () -> Unit
) : Element(Direction.COLUMN) {
    init {
        width = Size.Fill
        height = Size.Fill
        padding = insets(12, 8)
        gap = 8f
        +row {
            gap = 8f
            +button("< Back", onClick = onBack)
            +Text(category.name)
        }
        +ScrollArea().apply {
            padding = Insets(right = 10f)
            gap = 3f
            category.settings
                .mapNotNull { name -> ChatFilter.settings.find { it.name == name } }
                .forEach { setting -> +createSettingRow(setting).apply { visible = setting::shouldShowInGui } }
            if (category.patterns.isNotEmpty()) {
                +divider()
                +WrappedText(
                    "Switch off messages you want to see again. Change turns one into your own rule. * stands for any text.",
                    Theme::textMuted
                ).apply { width = Size.Fill }
                category.patterns.forEach { +createPatternRow(it, onChange) }
            }
        }
    }

    private fun createPatternRow(pattern: Regex, onChange: (Regex) -> Unit): Element {
        val readable = BuiltInRules.readable(pattern)
        val editable = readable.isNotBlank() && readable != "*"
        return row {
            width = Size.Fill
            height = 26.units
            padding = insets(horizontal = 8)
            gap = 8f
            background(4) { if (hovered) Theme.moduleRowHover() else Theme.moduleRow() }
            +ToggleSwitch { !BuiltInRules.isOff(pattern) }.apply {
                onClick = { BuiltInRules.setOff(pattern, !BuiltInRules.isOff(pattern)) }
            }
            val label = if (editable) readable else "(empty lines)"
            tooltip = label
            +Text(label).apply { width = Size.Fill }
            if (editable) +button("Change") { onChange(pattern) }
        }
    }
}
