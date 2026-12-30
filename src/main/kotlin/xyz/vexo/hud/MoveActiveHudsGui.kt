package xyz.vexo.hud

import com.mojang.blaze3d.platform.InputConstants
import java.awt.Color
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import xyz.vexo.Vexo.mc
import xyz.vexo.clickgui.ClickGui
import xyz.vexo.clickgui.GuiPrefs
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.clickgui.theme.Theme.withAlpha
import xyz.vexo.config.ConfigManager
import xyz.vexo.config.impl.HudSetting
import xyz.vexo.utils.renderString

/** Screen for moving and scaling the HUDs that are currently active. */
class MoveActiveHudsGui : Screen(Component.literal("Move HUD")) {
    private val huds = HudManager.getActiveHuds().map { MovableHud(it) }
    private var selected: MovableHud? = null
    private var hovered: MovableHud? = null
    private var dragging = false
    private var grabX = 0f
    private var grabY = 0f
    private var dragX = 0f
    private var dragY = 0f
    private var guideX: Float? = null
    private var guideY: Float? = null
    private var alignedHuds = emptyList<MovableHud>()

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        graphics.fill(0, 0, width, height, DIM.rgb)
        // Applied every frame, so pressing or releasing Shift takes effect without moving the mouse.
        if (dragging) selected?.let(::drag)
        if (GuiPrefs.hudGrid) drawGrid(graphics)
        drawGridButton(graphics, mouseX, mouseY)
        if (huds.isEmpty()) {
            drawCentered(graphics, "No active HUDs. Enable a feature with a HUD first.", height / 2f, Theme.textMuted())
        }
        drawCentered(graphics, "Drag to move  ·  Scroll to resize  ·  Arrow keys to nudge (Shift: 10px)  ·  I opens the settings", height - 34f, Theme.textPrimary())
        drawCentered(graphics, "Hold Shift while dragging to stop snapping  ·  G toggles the grid  ·  R resets the size  ·  ESC saves", height - 22f, Theme.textMuted())

        guideX?.let { graphics.fill(it.roundToInt(), 0, it.roundToInt() + 1, height, Theme.accent().withAlpha(180).rgb) }
        guideY?.let { graphics.fill(0, it.roundToInt(), width, it.roundToInt() + 1, Theme.accent().withAlpha(180).rgb) }

        selected?.let { drawCenterGuides(graphics, it) }

        hovered = if (dragging) selected else hudAt(mouseX.toDouble(), mouseY.toDouble())
        huds.forEach { it.draw(graphics, it === hovered, it === selected, it in alignedHuds) }
        (hovered ?: selected)?.drawLabel(graphics)
    }

    private fun drawCenterGuides(graphics: GuiGraphicsExtractor, hud: MovableHud) {
        val glow = Theme.accent().withAlpha(110).rgb
        val line = Theme.accent().withAlpha(255).rgb
        if (isCentered(hud.boxX, hud.boxWidth, width)) {
            graphics.fill(width / 2 - 1, 0, width / 2 + 2, height, glow)
            graphics.fill(width / 2, 0, width / 2 + 1, height, line)
        }
        if (isCentered(hud.boxY, hud.boxHeight, height)) {
            graphics.fill(0, height / 2 - 1, width, height / 2 + 2, glow)
            graphics.fill(0, height / 2, width, height / 2 + 1, line)
        }
    }

    private fun drawCentered(graphics: GuiGraphicsExtractor, text: String, y: Float, color: Color) =
        renderString(graphics, text, (width - mc.font.width(text)) / 2f, y, 1f, color.rgb)

    private fun drawGrid(graphics: GuiGraphicsExtractor) {
        val color = Color(255, 255, 255, 25).rgb
        val centerColor = Theme.accent().withAlpha(90).rgb
        for (x in gridLines(width)) graphics.fill(x, 0, x + 1, height, if (x == width / 2) centerColor else color)
        for (y in gridLines(height)) graphics.fill(0, y, width, y + 1, if (y == height / 2) centerColor else color)
    }

    /** The grid starts at the screen center, so the center is always a line. */
    private fun gridLines(size: Int) = (size / 2) % GRID_SIZE until size step GRID_SIZE

    private val gridButtonLabel get() = if (GuiPrefs.hudGrid) "Grid: On" else "Grid: Off"

    private fun isOnGridButton(x: Double, y: Double) =
        x >= width / 2 - BUTTON_WIDTH / 2 && x <= width / 2 + BUTTON_WIDTH / 2 && y >= BUTTON_TOP && y <= BUTTON_TOP + BUTTON_HEIGHT

    private fun drawGridButton(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        val hovered = isOnGridButton(mouseX.toDouble(), mouseY.toDouble())
        val color = if (GuiPrefs.hudGrid || hovered) Theme.accent() else Theme.control()
        val left = width / 2 - BUTTON_WIDTH / 2
        graphics.fill(left, BUTTON_TOP, left + BUTTON_WIDTH, BUTTON_TOP + BUTTON_HEIGHT, color.rgb)
        drawCentered(graphics, gridButtonLabel, BUTTON_TOP + 4f, Color.WHITE)
    }

    private fun toggleGrid() {
        GuiPrefs.hudGrid = !GuiPrefs.hudGrid
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        val hud = hudAt(event.x, event.y)
        if (hud == null && isOnGridButton(event.x, event.y)) {
            toggleGrid()
            return true
        }
        selected = hud
        dragging = hud != null
        if (hud != null) {
            grabX = event.x.toFloat() - hud.x
            grabY = event.y.toFloat() - hud.y
            this.dragX = event.x.toFloat()
            this.dragY = event.y.toFloat()
        }
        return dragging
    }

    override fun mouseDragged(event: MouseButtonEvent, dragX: Double, dragY: Double): Boolean {
        if (!dragging) return false
        this.dragX = event.x.toFloat()
        this.dragY = event.y.toFloat()
        return true
    }

    private fun drag(hud: MovableHud) {
        var x = dragX - grabX - BOX_INSET_X
        var y = dragY - grabY - BOX_INSET_Y
        guideX = null
        guideY = null
        alignedHuds = emptyList()

        if (!isShiftDown()) {
            val others = huds.filter { it !== hud }
            val snapX = snap(x, hud.boxWidth, width.toFloat(), others, { it.boxX to it.boxWidth })
            val snapY = snap(y, hud.boxHeight, height.toFloat(), others, { it.boxY to it.boxHeight })
            guideX = snapX?.line
            guideY = snapY?.line
            alignedHuds = snapX?.alignedHuds.orEmpty() + snapY?.alignedHuds.orEmpty()
            x = snapX?.start ?: if (GuiPrefs.hudGrid) snapToGrid(x, width) else x
            y = snapY?.start ?: if (GuiPrefs.hudGrid) snapToGrid(y, height) else y
        }

        hud.moveTo(x + BOX_INSET_X, y + BOX_INSET_Y)
    }

    private fun isShiftDown() = InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) ||
        InputConstants.isKeyDown(InputConstants.KEY_RSHIFT)

    private fun isCentered(start: Float, size: Float, screenSize: Int) =
        abs(start + size / 2 - screenSize / 2f) <= ALIGNED_TOLERANCE

    private fun snapToGrid(position: Float, screenSize: Int): Float {
        val origin = (screenSize / 2) % GRID_SIZE
        return (((position - origin) / GRID_SIZE).roundToInt() * GRID_SIZE + origin).toFloat()
    }

    /**
     * Aligns one axis to the screen or another HUD. Centers attract from further away than borders and win
     * over a border that is a bit closer.
     *
     * @return The best target, or null if nothing is close enough.
     */
    private fun snap(
        start: Float,
        size: Float,
        screenSize: Float,
        others: List<MovableHud>,
        startAndSize: (MovableHud) -> Pair<Float, Float>
    ): Snap? {
        val end = start + size
        val targets = buildList {
            fun alignStart(line: Float, hud: MovableHud? = null) = add(SnapTarget(line, line, abs(start - line), hud))
            fun alignEnd(line: Float, hud: MovableHud? = null) = add(SnapTarget(line - size, line, abs(end - line), hud))
            fun alignCenter(line: Float, hud: MovableHud? = null) =
                add(SnapTarget(line - size / 2, line, abs(start + size / 2 - line) / CENTER_PULL, hud))

            alignCenter(screenSize / 2)
            if (!GuiPrefs.hudGrid) {
                alignStart(MARGIN)
                alignEnd(screenSize - MARGIN)
            }
            others.forEach { other ->
                val (otherStart, otherSize) = startAndSize(other)
                val otherEnd = otherStart + otherSize
                alignCenter(otherStart + otherSize / 2, other)
                alignStart(otherStart, other)
                alignStart(otherEnd, other)
                alignEnd(otherStart, other)
                alignEnd(otherEnd, other)
            }
        }
        val maxDistance = if (GuiPrefs.hudGrid) GRID_SNAP_DISTANCE else SNAP_DISTANCE
        val best = targets.minBy { it.weightedDistance }
        if (best.weightedDistance > maxDistance) return null
        val alignedHuds = targets.filter { abs(it.start - best.start) <= ALIGNED_TOLERANCE }.mapNotNull { it.hud }
        return Snap(best.start, best.line, alignedHuds)
    }

    /** The snapped [start] and every HUD that is aligned with it there. */
    private class Snap(val start: Float, val line: Float, val alignedHuds: List<MovableHud>)

    /** Moves the HUD to [start], where it touches [line] of [hud], or of the screen if [hud] is null. */
    private class SnapTarget(val start: Float, val line: Float, val weightedDistance: Float, val hud: MovableHud?)

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        if (dragging) selected?.let(::drag)
        dragging = false
        guideX = null
        guideY = null
        alignedHuds = emptyList()
        return true
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        val hud = hudAt(mouseX, mouseY) ?: return false
        selected = hud
        hud.changeScale(if (scrollY > 0) SCALE_STEP else -SCALE_STEP)
        return true
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        if (event.key() == InputConstants.KEY_G) {
            toggleGrid()
            return true
        }
        if (event.key() == InputConstants.KEY_I) {
            hovered?.openSettings()
            return true
        }
        val hud = selected ?: return super.keyPressed(event)
        val step = if (event.hasShiftDown()) 10f else 1f
        when (event.key()) {
            InputConstants.KEY_LEFT -> hud.moveTo(hud.x - step, hud.y)
            InputConstants.KEY_RIGHT -> hud.moveTo(hud.x + step, hud.y)
            InputConstants.KEY_UP -> hud.moveTo(hud.x, hud.y - step)
            InputConstants.KEY_DOWN -> hud.moveTo(hud.x, hud.y + step)
            InputConstants.KEY_R -> hud.resetScale()
            else -> return super.keyPressed(event)
        }
        return true
    }

    private fun hudAt(x: Double, y: Double) = huds.lastOrNull { it.contains(x.toFloat(), y.toFloat()) }

    override fun removed() {
        ConfigManager.save()
        GuiPrefs.save()
    }

    override fun isPauseScreen() = false

    private inner class MovableHud(private val setting: HudSetting) {
        private val element = setting.getCurrentValue()
        val x get() = element.x.toFloat()
        val y get() = element.y.toFloat()
        val width get() = element.width
        val height get() = element.height

        val boxX get() = x - BOX_INSET_X
        val boxY get() = y - BOX_INSET_Y
        val boxWidth get() = width + 2 * BOX_INSET_X
        val boxHeight get() = height + 2 * BOX_INSET_Y

        private val left get() = (x - PADDING_X).roundToInt()
        private val top get() = (y - PADDING_Y).roundToInt()
        private val right get() = (x + width + PADDING_X).roundToInt()
        private val bottom get() = (y + height + PADDING_Y).roundToInt()

        fun contains(pointX: Float, pointY: Float) =
            pointX >= left && pointX <= right && pointY >= top && pointY <= bottom

        fun openSettings() {
            HudManager.moduleOf(setting)?.let { mc.gui.setScreen(ClickGui(it)) }
        }

        fun moveTo(newX: Float, newY: Float) = element.moveTo(newX, newY)

        fun changeScale(delta: Float) {
            element.scale = (element.scale + delta).coerceIn(MIN_SCALE, MAX_SCALE)
        }

        fun resetScale() {
            element.scale = element.defaultScale
        }

        fun draw(graphics: GuiGraphicsExtractor, hovered: Boolean, selected: Boolean, aligned: Boolean) {
            val active = hovered || selected
            val background = if (aligned) Theme.accent().withAlpha(90) else Color(255, 255, 255, if (active) 40 else 16)
            graphics.fill(left, top, right, bottom, background.rgb)
            val border = if (active || aligned) Theme.accent() else Color(255, 255, 255, 60)
            graphics.outline(left - 1, top - 1, right - left + 2, bottom - top + 2, border.rgb)
            element.segments.forEach {
                renderString(graphics, it.text, x + it.x * element.scale, y + it.y * element.scale, element.scale, Color(it.color).rgb)
            }
        }

        fun drawLabel(graphics: GuiGraphicsExtractor) {
            val text = "${HudManager.displayName(setting)}  ${String.format(Locale.ROOT, "%.1f", element.scale)}x"
            val labelWidth = mc.font.width(text) + 8
            val labelLeft = left.coerceAtMost(this@MoveActiveHudsGui.width - labelWidth).coerceAtLeast(0)
            val labelTop = if (top >= LABEL_HEIGHT + 2) top - LABEL_HEIGHT - 2 else bottom + 2
            graphics.fill(labelLeft, labelTop, labelLeft + labelWidth, labelTop + LABEL_HEIGHT, Theme.accent().withAlpha(230).rgb)
            renderString(graphics, text, labelLeft + 4f, labelTop + 3f, 1f, Color.WHITE.rgb)
        }
    }

    private companion object {
        val DIM = Color(0, 0, 0, 120)
        const val LABEL_HEIGHT = 14
        const val PADDING_X = 4f
        const val PADDING_Y = 3f
        const val BORDER = 1f
        const val BOX_INSET_X = PADDING_X + BORDER
        const val BOX_INSET_Y = PADDING_Y + BORDER
        const val MARGIN = 5f
        const val SNAP_DISTANCE = 5f
        // Smaller than half a grid cell, so the grid lines next to a HUD stay reachable.
        const val GRID_SNAP_DISTANCE = 3f
        const val CENTER_PULL = 1.6f
        const val GRID_SIZE = 10
        // HUD positions are rounded to whole pixels, so an aligned HUD can be off by half a pixel.
        const val ALIGNED_TOLERANCE = 0.51f
        const val BUTTON_WIDTH = 64
        const val BUTTON_HEIGHT = 16
        const val BUTTON_TOP = 8
        const val SCALE_STEP = 0.1f
        const val MIN_SCALE = 0.5f
        const val MAX_SCALE = 5f
    }
}
