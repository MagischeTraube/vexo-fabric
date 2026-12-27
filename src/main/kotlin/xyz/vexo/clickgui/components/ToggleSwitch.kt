package xyz.vexo.clickgui.components

import gg.essential.elementa.components.UIContainer
import gg.essential.elementa.components.UIRoundedRectangle
import gg.essential.elementa.constraints.CenterConstraint
import gg.essential.elementa.dsl.*
import xyz.vexo.clickgui.gpx
import xyz.vexo.clickgui.guiScale
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.clickgui.theme.colorTo
import xyz.vexo.clickgui.theme.xTo

/** Purely visual on/off switch; the owner handles clicks and calls [show]. */
class ToggleSwitch(initiallyOn: Boolean) : UIContainer() {

    private val track = UIRoundedRectangle(HEIGHT / 2f * guiScale)
    private val knob = UIRoundedRectangle(KNOB_SIZE / 2f * guiScale)

    init {
        constrain {
            width = WIDTH.gpx()
            height = HEIGHT.gpx()
        }

        track.constrain {
            width = 100.percent()
            height = 100.percent()
        }.setColor(trackColor(initiallyOn)) childOf this

        knob.constrain {
            x = knobX(initiallyOn)
            y = CenterConstraint()
            width = KNOB_SIZE.gpx()
            height = KNOB_SIZE.gpx()
        }.setColor(Theme.handle()) childOf this
    }

    fun show(on: Boolean) {
        track.colorTo(trackColor(on))
        knob.xTo(knobX(on))
    }

    private fun trackColor(on: Boolean) = if (on) Theme.accent() else Theme.toggleOff()

    private fun knobX(on: Boolean) = (if (on) WIDTH - KNOB_SIZE - KNOB_INSET else KNOB_INSET).gpx()

    companion object {
        const val WIDTH = 30f
        private const val HEIGHT = 16f
        private const val KNOB_SIZE = 12f
        private const val KNOB_INSET = 2f
    }
}
