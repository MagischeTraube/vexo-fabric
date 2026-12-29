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
    private var dragging = false
    private var grabX = 0f
    private var grabY = 0f
    private var dragX = 0f
    private var dragY = 0f
    private var guideX: Float? = null
    private var guideY: Float? = null

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        graphics.fill(0, 0, width, height, DIM.rgb)
        // Applied every frame, so pressing or releasing Shift takes effect without moving the mouse.
        if (dragging) selected?.let(::drag)
        if (GuiPrefs.hudGrid) drawGrid(graphics)
        drawGridButton(graphics, mouseX, mouseY)
        if (huds.isEmpty()) {
            drawCentered(graphics, "No active HUDs. Enable a feature with a HUD first.", height / 2f, Theme.textMuted())
        }
        drawCentered(graphics, "Drag to move  ·  Scroll to resize  ·  Arrow keys to nudge (Shift: 10px)", height - 34f, Theme.textPrimary())
        drawCentered(graphics, "Hold Shift while dragging to stop snapping  ·  G toggles the grid  ·  R resets the size  ·  ESC saves", height - 22f, Theme.textMuted())

        guideX?.let { graphics.fill(it.roundToInt(), 0, it.roundToInt() + 1, height, Theme.accent().withAlpha(180).rgb) }
        guideY?.let { graphics.fill(0, it.roundToInt(), width, it.roundToInt() + 1, Theme.accent().withAlpha(180).rgb) }

        val hovered = if (dragging) selected else hudAt(mouseX.toDouble(), mouseY.toDouble())
        huds.forEach { it.draw(graphics, it === hovered, it === selected) }
        (hovered ?: selected)?.drawLabel(graphics)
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
        var x = dragX - grabX
        var y = dragY - grabY
        guideX = null
        guideY = null

        if (!isShiftDown()) {
            if (GuiPrefs.hudGrid) {
                x = snapToGrid(x, width)
                y = snapToGrid(y, height)
            } else {
                val others = huds.filter { it !== hud }
                snap(x, hud.width, width.toFloat(), others.map { it.x to it.width })?.let { (snapped, guide) ->
                    x = snapped
                    guideX = guide
                }
                snap(y, hud.height, height.toFloat(), others.map { it.y to it.height })?.let { (snapped, guide) ->
                    y = snapped
                    guideY = guide
                }
            }
        }

        hud.moveTo(x, y)
    }

    private fun isShiftDown() = InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) ||
        InputConstants.isKeyDown(InputConstants.KEY_RSHIFT)

    private fun snapToGrid(position: Float, screenSize: Int): Float {
        val origin = (screenSize / 2) % GRID_SIZE
        return (((position - origin) / GRID_SIZE).roundToInt() * GRID_SIZE + origin).toFloat()
    }

    /**
     * Aligns one axis to the screen margins, the screen center or another HUD.
     *
     * @return The new start and the line it snapped to, or null if nothing is close enough.
     */
    private fun snap(start: Float, size: Float, screenSize: Float, others: List<Pair<Float, Float>>): Pair<Float, Float>? {
        // Each candidate pairs a line with the distance from the HUD's start to the edge that should touch it.
        val candidates = buildList {
            add(MARGIN to 0f)
            add(screenSize - MARGIN to size)
            add(screenSize / 2 to size / 2)
            others.forEach { (otherStart, otherSize) ->
                add(otherStart to 0f)
                add(otherStart + otherSize to size)
                add(otherStart + otherSize / 2 to size / 2)
            }
        }
        val (line, offset) = candidates.minBy { (line, offset) -> abs(start + offset - line) }
        return if (abs(start + offset - line) <= SNAP_DISTANCE) line - offset to line else null
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        if (dragging) selected?.let(::drag)
        dragging = false
        guideX = null
        guideY = null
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

        private val left get() = (x - PADDING_X).roundToInt()
        private val top get() = (y - PADDING_Y).roundToInt()
        private val right get() = (x + width + PADDING_X).roundToInt()
        private val bottom get() = (y + height + PADDING_Y).roundToInt()

        fun contains(pointX: Float, pointY: Float) =
            pointX >= left && pointX <= right && pointY >= top && pointY <= bottom

        fun moveTo(newX: Float, newY: Float) = element.moveTo(newX, newY)

        fun changeScale(delta: Float) {
            element.scale = (element.scale + delta).coerceIn(MIN_SCALE, MAX_SCALE)
        }

        fun resetScale() {
            element.scale = element.defaultScale
        }

        fun draw(graphics: GuiGraphicsExtractor, hovered: Boolean, selected: Boolean) {
            val active = hovered || selected
            graphics.fill(left, top, right, bottom, Color(255, 255, 255, if (active) 40 else 16).rgb)
            val border = if (active) Theme.accent() else Color(255, 255, 255, 60)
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
        const val MARGIN = 5f
        const val SNAP_DISTANCE = 5f
        const val GRID_SIZE = 10
        const val BUTTON_WIDTH = 64
        const val BUTTON_HEIGHT = 16
        const val BUTTON_TOP = 8
        const val SCALE_STEP = 0.1f
        const val MIN_SCALE = 0.5f
        const val MAX_SCALE = 5f
    }
}
