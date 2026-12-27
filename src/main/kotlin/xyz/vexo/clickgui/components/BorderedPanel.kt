package xyz.vexo.clickgui.components

import gg.essential.elementa.components.UIContainer
import gg.essential.elementa.components.UIRoundedRectangle
import gg.essential.elementa.dsl.*
import xyz.vexo.clickgui.theme.Theme
import java.awt.Color

class BorderedPanel(radius: Float, fill: Color) : UIContainer() {

    init {
        UIRoundedRectangle(radius).constrain {
            width = 100.percent()
            height = 100.percent()
        }.setColor(Theme.windowBorder()) childOf this

        UIRoundedRectangle(radius - 1f).constrain {
            x = 1.pixel()
            y = 1.pixel()
            width = 100.percent() - 2.pixels()
            height = 100.percent() - 2.pixels()
        }.setColor(fill) childOf this
    }
}
