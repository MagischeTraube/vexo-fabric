package xyz.vexo.clickgui.components.settings

import gg.essential.elementa.components.UIContainer
import gg.essential.elementa.constraints.CenterConstraint
import gg.essential.elementa.dsl.*
import xyz.vexo.clickgui.components.GuiText
import xyz.vexo.clickgui.components.PillButton
import xyz.vexo.clickgui.gpx
import xyz.vexo.clickgui.textScale
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.config.impl.HudSetting

class HudSettingComponent(
    setting: HudSetting,
    onMoveClick: () -> Unit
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

        PillButton("Move", onMoveClick).constrain {
            x = 12.gpx(true)
            y = CenterConstraint()
        } childOf this
    }
}
