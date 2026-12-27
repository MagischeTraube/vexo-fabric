package xyz.vexo.hud

import java.awt.Color
import kotlin.math.roundToInt
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import xyz.vexo.Vexo.mc
import xyz.vexo.clickgui.components.ClickGuiColor
import xyz.vexo.config.ConfigManager
import xyz.vexo.config.impl.HudSetting
import xyz.vexo.utils.renderString

/** Screen for moving and scaling the HUDs that are currently active. */
class MoveActiveHudsGui : Screen(Component.literal("Move HUD")) {
    private val huds = HudManager.getActiveHuds().map { MovableHud(it) }
    private var dragged: MovableHud? = null

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        drawCentered(graphics, "Move HUD Elements - Drag to reposition", 10f, 1.5f, ClickGuiColor.ACCENT_COLOR)
        drawCentered(graphics, "Press ESC to save and exit", 35f, 1f, ClickGuiColor.GRAY_TEXT_COLOR)
        if (huds.isEmpty()) drawCentered(graphics, "No active HUDs found", height / 2f, 1.2f, ClickGuiColor.GRAY_TEXT_COLOR)
        huds.forEach { it.draw(graphics) }
    }

    private fun drawCentered(graphics: GuiGraphicsExtractor, text: String, y: Float, scale: Float, color: Color) =
        renderString(graphics, text, (width - mc.font.width(text) * scale) / 2, y, scale, color.rgb)

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        dragged = hudAt(event.x, event.y)
        return dragged != null
    }

    override fun mouseDragged(event: MouseButtonEvent, dragX: Double, dragY: Double): Boolean {
        dragged?.moveBy(dragX.toFloat(), dragY.toFloat())
        return dragged != null
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        dragged = null
        return true
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        val hud = hudAt(mouseX, mouseY) ?: return false
        hud.changeScale(if (scrollY > 0) 0.1f else -0.1f)
        return true
    }

    private fun hudAt(x: Double, y: Double) = huds.lastOrNull { it.contains(x.toFloat(), y.toFloat()) }

    override fun removed() {
        huds.forEach { it.savePosition() }
        ConfigManager.save()
    }

    override fun isPauseScreen() = false

    private inner class MovableHud(private val setting: HudSetting) {
        private val element = setting.getCurrentValue()
        private val segments = element.preview ?: element.text.split('\n').mapIndexed { line, text ->
            PreviewSegment(text, 0, line * LINE_HEIGHT, ClickGuiColor.WHITE_TEXT_COLOR.rgb)
        }
        private val contentWidth = segments.maxOfOrNull { it.x + mc.font.width(it.text) } ?: 0
        private val contentHeight = segments.maxOfOrNull { it.y + LINE_HEIGHT } ?: 0

        private var x = element.x.toFloat()
        private var y = element.y.toFloat()
        private val left get() = x - PADDING_X
        private val top get() = y - PADDING_Y
        private val outerWidth get() = contentWidth * element.scale + 2 * PADDING_X
        private val outerHeight get() = contentHeight * element.scale + 2 * PADDING_Y

        fun contains(pointX: Float, pointY: Float) =
            pointX in left..left + outerWidth && pointY in top..top + outerHeight

        fun moveBy(deltaX: Float, deltaY: Float) {
            x = (x + deltaX).coerceIn(0f, (width - outerWidth + PADDING_X).coerceAtLeast(0f))
            y = (y + deltaY).coerceIn(0f, (height - outerHeight + PADDING_Y).coerceAtLeast(0f))
        }

        fun changeScale(delta: Float) {
            element.scale = (element.scale + delta).coerceAtLeast(0.1f)
        }

        fun draw(graphics: GuiGraphicsExtractor) {
            graphics.outline(
                left.roundToInt() - 1, top.roundToInt() - 1,
                outerWidth.roundToInt() + 2, outerHeight.roundToInt() + 2, ClickGuiColor.ACCENT_COLOR.rgb
            )
            segments.forEach {
                val color = Color(it.color).rgb
                renderString(graphics, it.text, x + it.x * element.scale, y + it.y * element.scale, element.scale, color)
            }
        }

        fun savePosition() = setting.setPos(x.roundToInt(), y.roundToInt())
    }

    private companion object {
        const val LINE_HEIGHT = 9
        const val PADDING_X = 5f
        const val PADDING_Y = 3f
    }
}
