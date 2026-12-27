package xyz.vexo.clickgui.components.settings

import gg.essential.elementa.UIComponent
import gg.essential.elementa.components.UIContainer
import gg.essential.elementa.constraints.ChildBasedMaxSizeConstraint
import gg.essential.elementa.dsl.*
import gg.essential.universal.UScreen
import xyz.vexo.Vexo.mc
import xyz.vexo.clickgui.components.Tooltip
import xyz.vexo.config.Setting
import xyz.vexo.config.impl.*
import xyz.vexo.hud.MoveActiveHudsGui

fun createSettingRow(setting: Setting<*>, onUpdate: () -> Unit): UIComponent {
    val row = UIContainer().constrain {
        width = 100.percent()
        height = ChildBasedMaxSizeConstraint()
    }
    createSettingComponent(setting, onUpdate) childOf row

    row.onMouseEnter { Tooltip.show(setting.description, row) }
    row.onMouseLeave { Tooltip.hide() }
    return row
}

private fun createSettingComponent(setting: Setting<*>, onUpdate: () -> Unit): UIComponent = when (setting) {
    is BooleanSetting -> BooleanSettingComponent(setting, onUpdate)
    is SliderSetting -> SliderSettingComponent(setting, onUpdate)
    is StringSetting -> StringSettingComponent(setting)
    is SelectorSetting -> SelectorSettingComponent(setting, onUpdate)
    is ColorSetting -> ColorSettingComponent(setting)
    is ButtonSetting -> ButtonSettingComponent(setting)
    is KeybindSetting -> KeybindSettingComponent(setting)
    is HudSetting -> HudSettingComponent(setting) {
        mc.execute { UScreen.displayScreen(MoveActiveHudsGui()) }
    }
    else -> UIContainer()
}
