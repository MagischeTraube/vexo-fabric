package xyz.vexo.utils

import java.awt.Color

private const val CYCLE_MS = 5_000L

/** A color that, with [chroma], runs through all hues and keeps the saturation, brightness and alpha of [base]. */
data class ChromaColor(val base: Color, val chroma: Boolean = false) {
    val current: Color get() = if (chroma) atHue(currentHue()) else base

    private fun atHue(hue: Float): Color {
        val (_, saturation, brightness) = Color.RGBtoHSB(base.red, base.green, base.blue, null)
        val color = Color.getHSBColor(hue, saturation, brightness)
        return Color(color.red, color.green, color.blue, base.alpha)
    }

    companion object {
        fun currentHue(): Float = System.currentTimeMillis() % CYCLE_MS / CYCLE_MS.toFloat()
    }
}
