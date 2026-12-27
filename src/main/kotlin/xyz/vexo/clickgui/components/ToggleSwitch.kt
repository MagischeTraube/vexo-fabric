package xyz.vexo.clickgui.components

import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.ui.Canvas
import xyz.vexo.ui.Element
import xyz.vexo.ui.SmoothFloat
import xyz.vexo.ui.units

class ToggleSwitch(private val isOn: () -> Boolean) : Element() {
    private val position = SmoothFloat { if (isOn()) 1f else 0f }

    init {
        width = WIDTH.units
        height = HEIGHT.units
        background(HEIGHT / 2) { if (isOn()) Theme.accent() else Theme.toggleOff() }
    }

    override fun drawContent(canvas: Canvas) {
        val travel = WIDTH - KNOB_SIZE - 2 * KNOB_INSET
        val knobLeft = left + KNOB_INSET + travel * position.get()
        canvas.fill(knobLeft, top + KNOB_INSET, KNOB_SIZE, KNOB_SIZE, Theme.handle(), KNOB_SIZE / 2)
    }

    private companion object {
        const val WIDTH = 30f
        const val HEIGHT = 16f
        const val KNOB_SIZE = 12f
        const val KNOB_INSET = 2f
    }
}
