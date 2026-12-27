package xyz.vexo.features.impl.misc.inventorypresets

import java.awt.Color
import net.minecraft.client.gui.screens.Screen
import xyz.vexo.Vexo.mc
import xyz.vexo.clickgui.components.divider
import xyz.vexo.clickgui.guiScaleFor
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.clickgui.theme.Theme.withAlpha
import xyz.vexo.features.impl.misc.InventoryPresets
import xyz.vexo.features.impl.misc.InventoryPresets.Section
import xyz.vexo.ui.Element
import xyz.vexo.ui.ScrollArea
import xyz.vexo.ui.Size
import xyz.vexo.ui.Text
import xyz.vexo.ui.TextInput
import xyz.vexo.ui.UiScreen
import xyz.vexo.ui.column
import xyz.vexo.ui.insets
import xyz.vexo.ui.row
import xyz.vexo.ui.stack
import xyz.vexo.ui.units

class InventoryPresetGui(
    private val previousScreen: Screen?,
    private val section: Section
) : UiScreen(
    when (section) {
        Section.SLOT_BINDING -> "Slot Binding Presets"
        Section.LOADOUTS -> "Loadout Presets"
    }
) {
    override val scale get() = guiScaleFor(WIDTH, HEIGHT)

    private val presetList = ScrollArea().apply {
        padding = insets(SIDE_PADDING, 5)
        gap = 5f
    }

    init {
        root.background(color = Theme::overlayScrim)
        root.onClick = { onClose() }
        root.add(column {
            width = WIDTH.units
            height = HEIGHT.units
            background(12, { Theme.glow(140) }, Theme::window)
            onClick = {}
            +createHeader()
            +divider()
            +presetList
            +divider()
            +createSaveRow()
        })
        refreshPresetList()
    }

    private fun createHeader() = row {
        width = Size.Fill
        height = 53.units
        padding = insets(horizontal = SIDE_PADDING)
        +Text(title.string, 1.68f, color = Theme::accent).apply { width = Size.Fill }
        +stack {
            width = 24.units
            height = 24.units
            onClick = { onClose() }
            +Text("x", 1.44f, color = { if (hovered) Theme.textPrimary() else Theme.textMuted() })
        }
    }

    private fun createSaveRow() = row {
        width = Size.Fill
        height = 72.units
        padding = insets(horizontal = SIDE_PADDING)
        gap = 16f
        val nameInput = TextInput(placeholder = "Type here to save preset")
        +row {
            width = Size.Fill
            height = 29.units
            padding = insets(horizontal = 7)
            background(5, color = Theme::inputBackground)
            onClick = { screen.focus(nameInput) }
            +nameInput
        }
        +actionButton("Save Current", 108f, 29f, Theme::accent) {
            val name = nameInput.text.trim()
            if (name.isEmpty()) return@actionButton
            InventoryPresets.savePreset(section, name)
            nameInput.replaceText("")
            refreshPresetList()
        }
    }

    private fun refreshPresetList() {
        presetList.clear()
        val names = InventoryPresets.presetNames(section)
        if (names.isEmpty()) presetList.add(Text("No presets saved yet", color = Theme::textMuted))
        names.forEach { presetList.add(createPresetRow(it)) }
    }

    private fun createPresetRow(name: String): Element = row {
        width = Size.Fill
        height = 36.units
        gap = 6f
        +createNameField(name)
        +actionButton("Save", color = Theme::success) { InventoryPresets.savePreset(section, name) }
        +actionButton("Load", color = Theme::accent) { InventoryPresets.loadPreset(section, name) }
        +actionButton("Delete", color = Theme::toggleOff) {
            InventoryPresets.deletePreset(section, name)
            refreshPresetList()
        }
    }

    private fun createNameField(name: String): Element = row {
        width = Size.Fill
        height = 22.units
        padding = insets(horizontal = 6)
        val input = TextInput(name)
        input.onDone = {
            val newName = input.text.trim()
            val renamed = newName.isNotEmpty() && newName != name && InventoryPresets.renamePreset(section, name, newName)
            if (renamed) refreshPresetList() else input.replaceText(name)
        }
        background(4) { if (input.focused) Theme.inputBackground() else Theme.inputBackground().withAlpha(0) }
        onClick = { screen.focus(input) }
        +input
    }

    private fun actionButton(
        label: String,
        buttonWidth: Float = 56f,
        buttonHeight: Float = 24f,
        color: () -> Color,
        action: () -> Unit
    ): Element = stack {
        width = buttonWidth.units
        height = buttonHeight.units
        background(4) { if (hovered) Theme.accentHover() else color() }
        onClick = { action() }
        +Text(label, color = Theme::textOnAccent)
    }

    override fun onClose() = mc.gui.setScreen(previousScreen)

    private companion object {
        const val WIDTH = 384f
        const val HEIGHT = 360f
        const val SIDE_PADDING = 22f
    }
}
