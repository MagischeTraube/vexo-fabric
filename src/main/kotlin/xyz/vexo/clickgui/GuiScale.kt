package xyz.vexo.clickgui

import kotlin.math.min
import xyz.vexo.Vexo.mc

private const val WINDOW_WIDTH = 540f
private const val WINDOW_HEIGHT = 340f
private const val MIN_CONTENT_WIDTH = 480f
private const val MIN_CONTENT_HEIGHT = 340f
private const val MAX_WINDOW_SHARE = 0.96f
private const val MIN_SCALE = 0.6f

val clickGuiWidth: Float
    get() = min(WINDOW_WIDTH * GuiPrefs.sizeMultiplier(), mc.window.guiScaledWidth * GuiPrefs.maxWindowShare())

val clickGuiHeight: Float
    get() = min(WINDOW_HEIGHT * GuiPrefs.sizeMultiplier(), mc.window.guiScaledHeight * GuiPrefs.maxWindowShare())

/** Follows the feature size, reduced only when the game window is small, never because of the GUI size. */
fun clickGuiScale(): Float =
    min(GuiPrefs.featureSizeMultiplier(), scaleToFit(MIN_CONTENT_WIDTH, MIN_CONTENT_HEIGHT, MAX_WINDOW_SHARE))

/**
 * Scales a screen of the given unscaled size as a whole with the GUI size, but keeps it inside the game window.
 * Two size levels smaller than the ClickGui window.
 */
fun guiScaleFor(width: Float, height: Float): Float {
    val windowLevel = (GuiPrefs.scale - 2).coerceAtLeast(1)
    val shrinkBelowLowestLevel = when (GuiPrefs.scale) {
        1 -> 0.8f
        2 -> 0.9f
        else -> 1f
    }
    return shrinkBelowLowestLevel *
        min(GuiPrefs.sizeMultiplier(windowLevel), scaleToFit(width, height, GuiPrefs.maxWindowShare(windowLevel)))
}

private fun scaleToFit(width: Float, height: Float, windowShare: Float): Float =
    (windowShare * min(mc.window.guiScaledWidth / width, mc.window.guiScaledHeight / height)).coerceAtLeast(MIN_SCALE)
