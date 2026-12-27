package xyz.vexo.clickgui.components

import gg.essential.elementa.components.ScrollComponent
import gg.essential.elementa.components.UIContainer
import gg.essential.elementa.components.UIRoundedRectangle
import gg.essential.elementa.dsl.*
import xyz.vexo.clickgui.gpx
import xyz.vexo.clickgui.theme.Theme

class SlimScrollArea(sidePadding: Float) : UIContainer() {

    val content: ScrollComponent = ScrollComponent("", innerPadding = 0f)

    init {
        content.constrain {
            x = sidePadding.gpx()
            width = 100.percent() - (2 * sidePadding).gpx()
            height = 100.percent()
        } childOf this

        val track = UIContainer().constrain {
            x = 4.gpx(true)
            width = 3.gpx()
            height = 100.percent()
        } childOf this

        val bar = UIRoundedRectangle(1.5f)
        bar.constrain { width = 100.percent() }.setColor(Theme.toggleOff())
        bar childOf track
        content.setVerticalScrollBarComponent(bar, true)
    }
}
