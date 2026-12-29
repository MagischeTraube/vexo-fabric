package xyz.vexo.ui

import java.awt.Color
import kotlin.math.exp
import kotlin.math.roundToInt
import xyz.vexo.clickgui.GuiPrefs

private const val SPEED = 25f

/** Follows [target] smoothly, or immediately when animations are turned off. */
class SmoothFloat(initial: Float? = null, private val target: () -> Float) {
    private var value = initial
    private var lastUpdate = System.nanoTime()

    fun get(): Float {
        val now = System.nanoTime()
        val seconds = (now - lastUpdate) / 1e9f
        lastUpdate = now

        val goal = target()
        val previous = value?.takeIf { GuiPrefs.animations } ?: goal
        return (goal + (previous - goal) * exp(-SPEED * seconds)).also { value = it }
    }
}

/** Fades the channels weighted by alpha, so a faint white does not flash grey on the way to a solid color. */
class SmoothColor(private val target: () -> Color) {
    private val red = SmoothFloat { target().run { red * alpha / 255f } }
    private val green = SmoothFloat { target().run { green * alpha / 255f } }
    private val blue = SmoothFloat { target().run { blue * alpha / 255f } }
    private val alpha = SmoothFloat { target().alpha.toFloat() }

    fun get(): Color {
        val weighted = listOf(red.get(), green.get(), blue.get())
        val opacity = alpha.get()
        if (opacity < 0.5f) return target().run { Color(red, green, blue, 0) }

        val (r, g, b) = weighted.map { (it * 255f / opacity).roundToInt().coerceIn(0, 255) }
        return Color(r, g, b, opacity.roundToInt().coerceIn(0, 255))
    }
}
