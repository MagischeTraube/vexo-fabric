package xyz.vexo.clickgui

import gg.essential.elementa.constraints.PixelConstraint
import gg.essential.elementa.constraints.SiblingConstraint
import gg.essential.elementa.dsl.pixels
import gg.essential.universal.UResolution
import kotlin.math.min

private const val WINDOW_WIDTH = 540f
private const val WINDOW_HEIGHT = 340f
private const val MIN_CONTENT_WIDTH = 480f
private const val MIN_CONTENT_HEIGHT = 340f
private const val MAX_WINDOW_SHARE = 0.96f
private const val MIN_SCALE = 0.6f

private var currentScale: () -> Float = ::clickGuiScale

val guiScale: Float get() = currentScale()

val clickGuiWidth: Float
    get() = min(WINDOW_WIDTH * GuiPrefs.sizeMultiplier(), UResolution.scaledWidth * GuiPrefs.maxWindowShare())

val clickGuiHeight: Float
    get() = min(WINDOW_HEIGHT * GuiPrefs.sizeMultiplier(), UResolution.scaledHeight * GuiPrefs.maxWindowShare())

/** Scales with the feature size, reduced only when the game window is small, never because of the GUI size. */
fun useClickGuiScale() {
    currentScale = ::clickGuiScale
}

/** Scales a screen of the given unscaled size as a whole with the GUI size, but keeps it inside the game window. */
fun fitGuiScaleTo(width: Float, height: Float) {
    currentScale = {
        val fittingScale = GuiPrefs.maxWindowShare() * min(UResolution.scaledWidth / width, UResolution.scaledHeight / height)
        min(GuiPrefs.sizeMultiplier(), fittingScale.coerceAtLeast(MIN_SCALE))
    }
}

private fun clickGuiScale(): Float {
    val fittingScale = MAX_WINDOW_SHARE *
        min(UResolution.scaledWidth / MIN_CONTENT_WIDTH, UResolution.scaledHeight / MIN_CONTENT_HEIGHT)
    return min(GuiPrefs.featureSizeMultiplier(), fittingScale.coerceAtLeast(MIN_SCALE))
}

/**
 * Scales a pixel value by the current GUI scale and returns a [PixelConstraint].
 *
 * @param alignOpposite Whether to align the constraint to the opposite edge
 * @param alignOutside Whether to align the constraint outside the parent
 */
fun Number.gpx(alignOpposite: Boolean = false, alignOutside: Boolean = false): PixelConstraint =
    (toFloat() * guiScale).pixels(alignOpposite, alignOutside)

/**
 * Creates a scaled [SiblingConstraint] based on the current GUI scale.
 *
 * @param padding The base padding value to scale
 * @param alignOpposite Whether to align the constraint to the opposite edge
 */
fun gsib(padding: Float = 0f, alignOpposite: Boolean = false): SiblingConstraint =
    SiblingConstraint(padding * guiScale, alignOpposite)
