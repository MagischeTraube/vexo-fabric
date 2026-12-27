package xyz.vexo.features.impl.misc.inventorypresets

import xyz.vexo.clickgui.components.settings.keyName
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.ui.Element
import xyz.vexo.ui.Insets
import xyz.vexo.ui.ScrollArea
import xyz.vexo.ui.Size
import xyz.vexo.ui.Text
import xyz.vexo.ui.column
import xyz.vexo.ui.insets
import xyz.vexo.ui.row
import xyz.vexo.ui.units

/** Shows the presets of a group, or the settings of the one that was opened. */
class PresetPage<K>(
    private val group: PresetGroup<K>,
    private val createBindEditor: (Preset<K>) -> Element
) : Element() {

    init {
        width = Size.Fill
        height = Size.Fill
        showList()
    }

    fun createPreset() = open(group.create())

    fun showList() {
        clear()
        if (group.all.isEmpty()) add(Text("No presets yet", color = Theme::textMuted))
        add(ScrollArea().apply {
            padding = insets(12, 8)
            gap = 3f
            group.all.forEach { +createCard(it) }
        })
    }

    private fun open(preset: Preset<K>) {
        clear()
        add(PresetSettingsView(group, preset, createBindEditor(preset), ::open, ::showList))
    }

    private fun createCard(preset: Preset<K>) = row {
        width = Size.Fill
        height = 38.units
        padding = Insets(left = 12f, right = 10f)
        gap = 8f
        background(4) {
            when {
                group.active === preset -> Theme.navButtonSelected()
                hovered -> Theme.moduleRowHover()
                else -> Theme.moduleRow()
            }
        }
        onClick = { open(preset) }
        +column {
            width = Size.Fill
            gap = 3f
            +Text(preset.name)
            +Text(describe(preset), color = Theme::textMuted)
        }
        +useButton(group, preset)
        +Text("▶", color = Theme::textMuted)
    }

    private fun describe(preset: Preset<K>): String {
        val bindCount = preset.binds.size
        return listOfNotNull(
            "$bindCount ${group.bindNoun}${if (bindCount == 1) "" else "s"} bound",
            "Key ${keyName(preset.loadKey)}".takeIf { preset.loadKey != UNBOUND },
            "Auto: ${preset.autoLoad.displayName}".takeIf { preset.autoLoad != AutoLoad.NEVER }
        ).joinToString(" · ")
    }
}
