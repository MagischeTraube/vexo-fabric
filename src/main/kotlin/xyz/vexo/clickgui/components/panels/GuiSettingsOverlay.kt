package xyz.vexo.clickgui.components.panels

import kotlin.reflect.KMutableProperty0
import xyz.vexo.clickgui.GuiPrefs
import xyz.vexo.clickgui.components.ColorPicker
import xyz.vexo.clickgui.components.ToggleSwitch
import xyz.vexo.clickgui.components.button
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.clickgui.theme.Theme.withAlpha
import xyz.vexo.ui.Element
import xyz.vexo.ui.Insets
import xyz.vexo.ui.Size
import xyz.vexo.ui.SmoothFont
import xyz.vexo.ui.Text
import xyz.vexo.ui.column
import xyz.vexo.ui.insets
import xyz.vexo.ui.row
import xyz.vexo.ui.stack
import xyz.vexo.ui.units

class GuiSettingsOverlay(private val onClose: (GuiSettingsOverlay) -> Unit) : Element() {

    init {
        width = Size.Fill
        height = Size.Fill
        background(color = Theme::overlayScrim)
        onClick = { close() }

        +column {
            width = 300.units
            padding = insets(16, 16)
            gap = 2f
            background(6, Theme::windowBorder) { Theme.window().withAlpha(255) }
            onClick = {}

            +Text("GUI Settings", font = SmoothFont.BOLD)
            +Text("Tune the look & feel", color = Theme::textMuted).apply { height = 20.units }

            +toggleRow("Animations", GuiPrefs::animations)
            +toggleRow("Glass / Transparency", GuiPrefs::blurGlass)
            +toggleRow("Glow", GuiPrefs::glow)
            +toggleRow("Tooltips", GuiPrefs::tooltips)
            +toggleRow("Highlight Enabled Rows", GuiPrefs::highlightRows)
            +sizeRow("GUI Size", GuiPrefs::scale)
            +sizeRow("Feature Size", GuiPrefs::featureScale)
            +optionRow("Accent color", stack {
                width = 22.units
                height = 14.units
                background(4, color = Theme::accent)
            })
            +ColorPicker(GuiPrefs.accent, allowAlpha = false, boxHeight = 60f) { GuiPrefs.accent = it }
                .apply { gap = 4f }

            +stack {
                width = Size.Fill
                padding = Insets(top = 10f)
                +button("Done") { close() }
            }
        }
    }

    private fun close() {
        GuiPrefs.save()
        onClose(this)
    }

    private fun optionRow(label: String, control: Element) = row {
        width = Size.Fill
        height = 21.units
        +Text(label).apply { width = Size.Fill }
        +control
    }

    private fun toggleRow(label: String, option: KMutableProperty0<Boolean>) =
        optionRow(label, ToggleSwitch(option)).apply { onClick = { option.set(!option.get()) } }

    private fun sizeRow(label: String, level: KMutableProperty0<Int>) = optionRow(label, row {
        +stepButton("-") { level.set(level.get() - 1) }
        +stack {
            width = 44.units
            +Text(color = Theme::accent) { level.get().toString() }
        }
        +stepButton("+") { level.set(level.get() + 1) }
    })

    private fun stepButton(symbol: String, onStep: () -> Unit) = stack {
        width = 18.units
        height = 18.units
        background(5) { if (hovered) Theme.accent() else Theme.control() }
        onClick = { onStep() }
        +Text(symbol)
    }
}
