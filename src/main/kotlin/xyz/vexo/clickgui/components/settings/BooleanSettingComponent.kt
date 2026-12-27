package xyz.vexo.clickgui.components.settings

import gg.essential.elementa.components.UIContainer
import gg.essential.elementa.constraints.CenterConstraint
import gg.essential.elementa.dsl.*
import xyz.vexo.clickgui.components.GuiText
import xyz.vexo.clickgui.components.ToggleSwitch
import xyz.vexo.clickgui.gpx
import xyz.vexo.clickgui.textScale
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.config.impl.BooleanSetting

class BooleanSettingComponent(
    setting: BooleanSetting,
    onUpdate: () -> Unit
) : UIContainer() {

    init {
        constrain {
            width = 100.percent()
            height = 30.gpx()
        }

        GuiText(setting.name).constrain {
            x = 12.gpx()
            y = CenterConstraint()
            textScale = 1.textScale()
        }.setColor(Theme.textPrimary()) childOf this

        val toggle = ToggleSwitch(setting.getCurrentValue()).constrain {
            x = 12.gpx(true)
            y = CenterConstraint()
        } childOf this

        onMouseClick {
            setting.updateValue(!setting.getCurrentValue())
            toggle.show(setting.getCurrentValue())
            onUpdate()
        }
    }
}
