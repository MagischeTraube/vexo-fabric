package xyz.vexo.features.impl.misc.inventorypresets

import net.minecraft.client.gui.screens.Screen
import xyz.vexo.Vexo.mc
import xyz.vexo.clickgui.clickGuiHeight
import xyz.vexo.clickgui.clickGuiScale
import xyz.vexo.clickgui.clickGuiWidth
import xyz.vexo.clickgui.components.accentButton
import xyz.vexo.clickgui.components.divider
import xyz.vexo.clickgui.components.navButton
import xyz.vexo.clickgui.components.settings.createSettingRow
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.config.impl.KeybindSetting
import xyz.vexo.features.impl.misc.InventoryPresets
import xyz.vexo.ui.Insets
import xyz.vexo.ui.Size
import xyz.vexo.ui.SmoothFont
import xyz.vexo.ui.Text
import xyz.vexo.ui.UiScreen
import xyz.vexo.ui.column
import xyz.vexo.ui.insets
import xyz.vexo.ui.row
import xyz.vexo.ui.stack
import xyz.vexo.ui.units

class InventoryPresetGui(private val previousScreen: Screen?) : UiScreen("Inventory Presets") {
    override val scale get() = clickGuiScale()

    private val slotBindingPage = PresetPage(InventoryPresets.slotBinding) { SlotBindEditor(InventoryPresets.slotBinding, it) }
    private val loadoutPage = PresetPage(InventoryPresets.loadouts, ::createLoadoutKeyEditor)
    private var page: PresetPage<*> = slotBindingPage

    private val content = stack {
        width = Size.Fill
        height = Size.Fill
        +page
    }

    private val frame = column {
        background(6, Theme::windowBorder, Theme::window)
        onClick = {}
        +createHeader()
        +divider()
        +row {
            width = Size.Fill
            height = Size.Fill
            +createSidebar()
            +divider().apply {
                width = 1.units
                height = Size.Fill
            }
            +content
        }
    }

    init {
        root.background(color = Theme::overlayScrim)
        root.add(frame)
    }

    override fun beforeLayout() {
        frame.width = (clickGuiWidth / scale).units
        frame.height = (clickGuiHeight / scale).units
    }

    private fun createHeader() = row {
        width = Size.Fill
        height = 37.units
        padding = Insets(left = 14f, right = 12f)
        gap = 8f
        +Text("VEXO", 2f, SmoothFont.BOLD, Theme::accent)
        +stack {
            width = Size.Fill
            padding = Insets(top = 5f)
            +Text(title.string, color = Theme::textMuted).apply { width = Size.Fill }
        }
        +stack {
            width = 22.units
            height = 22.units
            background(4) { if (hovered) Theme.accent() else Theme.control() }
            onClick = { onClose() }
            +Text("×", 1.4f)
        }
    }

    private fun createSidebar() = column {
        width = 121.units
        height = Size.Fill
        padding = insets(8, 8)
        gap = 3f
        +createPageButton("Slot Binding", slotBindingPage)
        +createPageButton("Loadouts", loadoutPage)
        +stack { height = Size.Fill }
        +accentButton("New Preset") { page.createPreset() }
    }

    private fun createPageButton(label: String, target: PresetPage<*>) = navButton(label, { page === target }) {
        page = target
        target.showList()
        content.clear()
        content.add(target)
    }

    private fun createLoadoutKeyEditor(preset: Preset<String>) = column {
        width = Size.Fill
        val labels = LOADOUT_SLOT_KEYS.mapIndexed { index, key -> key to "Loadout ${index + 1}" } +
            (PREVIOUS_PAGE_KEY to "Previous Page") + (NEXT_PAGE_KEY to "Next Page")
        labels.forEachIndexed { index, (key, label) ->
            if (index > 0) +divider()
            +createLoadoutKeyRow(preset, key, label)
        }
    }

    private fun createLoadoutKeyRow(preset: Preset<String>, key: String, label: String) =
        createSettingRow(KeybindSetting(label, default = preset.binds[key] ?: UNBOUND).apply {
            onChange = {
                InventoryPresets.loadouts.update { if (it == UNBOUND) preset.binds.remove(key) else preset.binds[key] = it }
            }
        })

    override fun onClose() = mc.gui.setScreen(previousScreen)
}
