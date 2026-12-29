package xyz.vexo.hud

import xyz.vexo.utils.formatNumber
import java.awt.Color
import kotlin.math.roundToInt
import xyz.vexo.Vexo.mc
import xyz.vexo.utils.renderedWidth
import xyz.vexo.utils.runAfterClientTicks
import xyz.vexo.utils.runAfterServerTicks

class HudElement(
    val name: String,
    var text: String,
    var scale: Float = 1f,
    initialVisible: Boolean = false
) {
    var visible: Boolean = initialVisible

    val defaultScale = scale

    /** Colored pieces shown on the move-HUD screen instead of [text], or null to show [text]. */
    var preview: List<PreviewSegment>? = null

    /** The position as a share of the screen size, from 0 to 1. */
    var relativeX = DEFAULT_POSITION
    var relativeY = DEFAULT_POSITION

    /** A position from an older config, in pixels until the screen size is known. */
    var pixelPosition: Pair<Int, Int>? = null

    val x: Int
        get() {
            convertPixelPosition()
            return onScreen(relativeX, mc.window.guiScaledWidth, width)
        }
    val y: Int
        get() {
            convertPixelPosition()
            return onScreen(relativeY, mc.window.guiScaledHeight, height)
        }

    val segments: List<PreviewSegment>
        get() = preview ?: text.split('\n').mapIndexed { line, content ->
            PreviewSegment(content, 0, line * LINE_HEIGHT, Color.WHITE.rgb)
        }

    val width: Float get() = (segments.maxOfOrNull { it.x + renderedWidth(it.text) } ?: 0) * scale
    val height: Float get() = (segments.maxOfOrNull { it.y + drawnHeight(it.text) } ?: 0) * scale

    private fun drawnHeight(text: String) =
        if (text.any { it in LETTERS_BELOW_BASELINE }) LINE_HEIGHT else LINE_HEIGHT - 1

    fun moveTo(pixelX: Float, pixelY: Float) {
        pixelPosition = null
        relativeX = pixelX.coerceIn(0f, maxStart(mc.window.guiScaledWidth, width)) / mc.window.guiScaledWidth
        relativeY = pixelY.coerceIn(0f, maxStart(mc.window.guiScaledHeight, height)) / mc.window.guiScaledHeight
    }

    private fun convertPixelPosition() {
        val (pixelX, pixelY) = pixelPosition ?: return
        pixelPosition = null
        relativeX = pixelX.toFloat() / mc.window.guiScaledWidth
        relativeY = pixelY.toFloat() / mc.window.guiScaledHeight
    }

    private fun onScreen(relative: Float, screenSize: Int, size: Float) =
        (relative * screenSize).coerceIn(0f, maxStart(screenSize, size)).roundToInt()

    private fun maxStart(screenSize: Int, size: Float) = (screenSize - size).coerceAtLeast(0f)

    /**
     * Shows the HudElement for a specified amount of ticks.
     *
     * @param ticks The amount of ticks to show the HudElement for.
     */
    fun showForXServerTicks(ticks: Int) {
        visible = true
        runAfterServerTicks(ticks) { visible = false }
    }

    /**
     * Shows the HudElement for a specified amount of ticks with a timer.
     * The timer will be updated every 2 ticks. (0.1 seconds)
     *
     * @param ticks The amount of ticks to show the HudElement for.
     */
    fun showForXServerTicksWithTimer(ticks: Int) {
        val originalText = text
        visible = true

        var ticksLeft = ticks

        fun updateTimer() {
            if (ticksLeft <= 0) {
                text = originalText
                visible = false
                return
            }

            val secondsLeft = ticksLeft / 20.0
            text = "$originalText ${formatNumber(secondsLeft)}s"

            ticksLeft -= 2

            runAfterServerTicks(2) {
                updateTimer()
            }
        }

        updateTimer()
    }


    /**
     * Shows the HudElement for a specified amount of ticks.
     *
     * @param ticks The amount of ticks to show the HudElement for.
     */
    fun showForXClientTicks(ticks: Int) {
        visible = true
        runAfterClientTicks(ticks) { visible = false }
    }
}

private const val LINE_HEIGHT = 9
private const val LETTERS_BELOW_BASELINE = "gjpqy,;_"
private const val DEFAULT_POSITION = 0.01f

/** A piece of preview text at [x], [y] in unscaled pixels, colored 0xRRGGBB. */
class PreviewSegment(val text: String, val x: Int, val y: Int, val color: Int)
