package xyz.vexo.ui

import java.awt.Color
import java.awt.RenderingHints
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.texture.AbstractTexture
import net.minecraft.world.item.ItemStack
import org.joml.Matrix3x2f
import xyz.vexo.Vexo.mc

/** Draws in units of [guiScale] GUI pixels. Everything is aligned to real screen pixels, so edges stay sharp. */
class Canvas(val graphics: GuiGraphicsExtractor, val guiScale: Float) {
    private val windowScale = mc.window.guiScale.toFloat()
    val pixelsPerUnit = guiScale * windowScale

    fun toPixels(units: Float) = (units * pixelsPerUnit).roundToInt()

    fun fill(x: Float, y: Float, width: Float, height: Float, color: Color, radius: Float = 0f) {
        val x0 = toPixels(x)
        val y0 = toPixels(y)
        val x1 = toPixels(x + width).coerceAtLeast(x0 + 1)
        val y1 = toPixels(y + height).coerceAtLeast(y0 + 1)
        val corner = toPixels(radius).coerceAtMost(minOf(x1 - x0, y1 - y0) / 2)
        drawQuads(roundedShape(corner), nineSlices(x0, y0, x1, y1, corner, CornerColors(color)))
    }

    fun gradient(x: Float, y: Float, width: Float, height: Float, colors: CornerColors) =
        drawQuads(roundedShape(0), listOf(Quad(toPixels(x), toPixels(y), toPixels(x + width), toPixels(y + height), 0f, 0f, 1f, 1f, colors)))

    fun item(stack: ItemStack, x: Float, y: Float, size: Float) {
        val pose = graphics.pose()
        pose.pushMatrix()
        pose.translate(toPixels(x) / windowScale, toPixels(y) / windowScale)
        pose.scale(size * guiScale / ITEM_SIZE)
        graphics.item(stack, 0, 0)
        pose.popMatrix()
    }

    fun clip(x: Float, y: Float, width: Float, height: Float, draw: () -> Unit) {
        graphics.enableScissor(
            floor(x * guiScale).toInt(), floor(y * guiScale).toInt(),
            ceil((x + width) * guiScale).toInt(), ceil((y + height) * guiScale).toInt()
        )
        val visibleArea = graphics.scissorStack.peek()
        if (visibleArea != null && visibleArea.width > 0 && visibleArea.height > 0) draw()
        graphics.disableScissor()
    }

    internal fun drawQuads(texture: AbstractTexture, quads: List<Quad>) {
        if (quads.isEmpty() || quads.all { it.colors.invisible }) return
        val pose = Matrix3x2f(graphics.pose()).scale(1 / windowScale)
        graphics.guiRenderState.addGuiElement(QuadsRenderState(texture, quads, pose, graphics.scissorStack.peek()))
    }

    private fun nineSlices(x0: Int, y0: Int, x1: Int, y1: Int, corner: Int, colors: CornerColors): List<Quad> {
        if (corner == 0) return listOf(Quad(x0, y0, x1, y1, 0f, 0f, 1f, 1f, colors))
        val size = 2f * corner + 1
        val uv = listOf(0f, corner / size, (corner + 1) / size, 1f)
        val xs = listOf(x0, x0 + corner, x1 - corner, x1)
        val ys = listOf(y0, y0 + corner, y1 - corner, y1)
        return (0..2).flatMap { row ->
            (0..2).map { column ->
                Quad(
                    xs[column], ys[row], xs[column + 1], ys[row + 1],
                    uv[column], uv[row], uv[column + 1], uv[row + 1], colors
                )
            }
        }.filter { it.x1 > it.x0 && it.y1 > it.y0 }
    }

    private companion object {
        const val ITEM_SIZE = 16f
        val roundedShapes = mutableMapOf<Int, AbstractTexture>()

        /** White square with rounded corners, one pixel larger than the corners so that its middle can be stretched. */
        fun roundedShape(corner: Int) = roundedShapes.getOrPut(corner) {
            val size = 2 * corner + 1
            val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
            val graphics = image.createGraphics()
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            graphics.color = Color.WHITE
            graphics.fill(RoundRectangle2D.Float(0f, 0f, size.toFloat(), size.toFloat(), 2f * corner, 2f * corner))
            graphics.dispose()
            image.toTexture("rounded corner $corner")
        }
    }
}
