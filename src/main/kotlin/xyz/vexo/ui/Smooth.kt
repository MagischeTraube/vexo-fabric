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

class SmoothColor(target: () -> Color) {
    private val red = SmoothFloat { target().red.toFloat() }
    private val green = SmoothFloat { target().green.toFloat() }
    private val blue = SmoothFloat { target().blue.toFloat() }
    private val alpha = SmoothFloat { target().alpha.toFloat() }

    fun get() = Color(red.get().roundToInt(), green.get().roundToInt(), blue.get().roundToInt(), alpha.get().roundToInt())
}
