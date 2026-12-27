package xyz.vexo.features.impl.misc.inventorypresets

import xyz.vexo.clickgui.components.ConfirmButton
import xyz.vexo.clickgui.components.button
import xyz.vexo.clickgui.components.divider
import xyz.vexo.clickgui.components.settings.createSettingRow
import xyz.vexo.clickgui.components.textField
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.config.impl.KeybindSetting
import xyz.vexo.config.impl.SelectorSetting
import xyz.vexo.ui.Direction
import xyz.vexo.ui.Element
import xyz.vexo.ui.Insets
import xyz.vexo.ui.ScrollArea
import xyz.vexo.ui.Size
import xyz.vexo.ui.SmoothFont
import xyz.vexo.ui.Text
import xyz.vexo.ui.TextInput
import xyz.vexo.ui.insets
import xyz.vexo.ui.row
import xyz.vexo.ui.stack
import xyz.vexo.ui.units

class PresetSettingsView<K>(
    private val group: PresetGroup<K>,
    private val preset: Preset<K>,
    bindEditor: Element,
    private val onOpen: (Preset<K>) -> Unit,
    private val onBack: () -> Unit
) : Element(Direction.COLUMN) {

    init {
        width = Size.Fill
        height = Size.Fill
        padding = Insets(bottom = 8f)
        +createHeader()
        +stack {
            width = Size.Fill
            padding = insets(horizontal = SIDE_PADDING)
            +divider()
        }
        +ScrollArea().apply {
            padding = Insets(left = SIDE_PADDING, top = 4f, right = SIDE_PADDING)
            +createNameRow()
            +divider()
            +createSettingRow(createLoadKeySetting())
            +divider()
            +createSettingRow(createAutoLoadSetting())
            +divider()
            +bindEditor
            +divider()
            +createActionRow()
        }
    }

    private fun createHeader() = row {
        width = Size.Fill
        height = 36.units
        padding = insets(horizontal = SIDE_PADDING)
        gap = 6f
        +button("◀ Back") { onBack() }
        +Text(font = SmoothFont.BOLD, color = Theme::accent) { preset.name }.apply { width = Size.Fill }
        +useButton(group, preset)
    }

    private fun createNameRow() = row {
        width = Size.Fill
        height = 34.units
        +Text("Name").apply { width = Size.Fill }
        val input = TextInput(preset.name)
        input.onDone = {
            group.rename(preset, input.text.trim())
            input.replaceText(preset.name)
        }
        +textField(input).apply { width = 150.units }
    }

    private fun createLoadKeySetting() =
        KeybindSetting("Load Key", "Loads this preset. Presets with the same key take turns", preset.loadKey).apply {
            onChange = { group.update { preset.loadKey = it } }
        }

    private fun createAutoLoadSetting() =
        SelectorSetting("Load Automatically", "Loads this preset when you enter the area", preset.autoLoad).apply {
            onChange = { group.update { preset.autoLoad = it } }
        }

    private fun createActionRow() = row {
        width = Size.Fill
        height = 36.units
        gap = 6f
        +stack { width = Size.Fill }
        +button("Duplicate") { onOpen(group.duplicate(preset)) }
        +ConfirmButton("Delete") {
            group.delete(preset)
            onBack()
        }
    }

    private companion object {
        const val SIDE_PADDING = 12f
    }
}

fun <K> useButton(group: PresetGroup<K>, preset: Preset<K>) = stack {
    +button("Use", Theme::accent, Theme::accentHover) { group.activate(preset) }
        .apply { visible = { group.active !== preset } }
    +Text("Active", color = Theme::accentText).apply { visible = { group.active === preset } }
}
