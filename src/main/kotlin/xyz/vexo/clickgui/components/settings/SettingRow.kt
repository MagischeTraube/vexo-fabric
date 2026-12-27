package xyz.vexo.clickgui.components.settings

import xyz.vexo.Vexo.mc
import xyz.vexo.clickgui.components.ColorPicker
import xyz.vexo.clickgui.components.ToggleSwitch
import xyz.vexo.clickgui.components.button
import xyz.vexo.clickgui.components.textField
import xyz.vexo.config.Setting
import xyz.vexo.config.impl.*
import xyz.vexo.hud.MoveActiveHudsGui
import xyz.vexo.ui.Element
import xyz.vexo.ui.Insets
import xyz.vexo.ui.Size
import xyz.vexo.ui.Text
import xyz.vexo.ui.TextInput
import xyz.vexo.ui.column
import xyz.vexo.ui.insets
import xyz.vexo.ui.row
import xyz.vexo.ui.stack
import xyz.vexo.ui.units

fun createSettingRow(setting: Setting<*>): Element = createRow(setting).apply {
    width = Size.Fill
    tooltip = setting.description
}

private fun createRow(setting: Setting<*>): Element = when (setting) {
    is BooleanSetting -> labeledRow(setting.name, ToggleSwitch(setting::getCurrentValue)).apply {
        onClick = { setting.updateValue(!setting.getCurrentValue()) }
    }
    is SliderSetting -> sliderRow(setting)
    is StringSetting -> stringRow(setting)
    is SelectorSetting -> labeledRow(setting.name, SelectorButton(setting))
    is ColorSetting -> colorRow(setting)
    is ButtonSetting -> labeledRow(setting.name, button(setting.label) { setting.onClick() })
    is KeybindSetting -> labeledRow(setting.name, KeybindButton(setting))
    is HudSetting -> labeledRow(setting.name, button("Move") { mc.gui.setScreen(MoveActiveHudsGui()) })
    else -> stack()
}

private fun labeledRow(label: String, control: Element) = row {
    width = Size.Fill
    height = 30.units
    +Text(label).apply { width = Size.Fill }
    +control
}

private fun sliderRow(setting: SliderSetting) = column {
    padding = Insets(top = 8f, bottom = 5f)
    gap = 5f
    val slider = Slider(setting)
    +row {
        width = Size.Fill
        +Text(setting.name).apply { width = Size.Fill }
        +slider.valueText
    }
    +slider
}

private fun stringRow(setting: StringSetting) = column {
    padding = insets(vertical = 7)
    gap = 6f
    +Text(setting.name)
    val input = TextInput(setting.getCurrentValue()) { setting.updateValue(it.replace("&&", "§")) }
    input.onDone = { input.replaceText(setting.getCurrentValue()) }
    +textField(input)
}

private fun colorRow(setting: ColorSetting) = column {
    var expanded = false
    +labeledRow(setting.name, stack {
        width = 30.units
        height = 16.units
        background(4, color = setting::getCurrentValue)
        onClick = { expanded = !expanded }
    })
    +column {
        width = Size.Fill
        padding = Insets(top = 2f, bottom = 10f)
        visible = { expanded }
        +ColorPicker(setting.color, setting.allowAlpha, setting.allowChroma) { setting.color = it }
    }
}
