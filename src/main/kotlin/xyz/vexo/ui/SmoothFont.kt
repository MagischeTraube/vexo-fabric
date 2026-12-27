package xyz.vexo.ui

import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.font.FontRenderContext
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.image.BufferedImage
import kotlin.math.ceil
import kotlin.math.roundToInt
import xyz.vexo.Vexo.mc
import xyz.vexo.utils.logError
import xyz.vexo.utils.renderString

/**
 * Draws a TrueType font from glyph atlases rasterized at the exact on-screen size, so text stays sharp.
 * Text with characters the font does not have is drawn in Minecraft's font.
 */
class SmoothFont private constructor(resource: String) {

    private val font: Font? = try {
        SmoothFont::class.java.getResourceAsStream(resource)
            .let { requireNotNull(it) { "Missing font $resource" } }
            .use { Font.createFont(Font.TRUETYPE_FONT, it) }
            .deriveFont(FONT_SIZE)
    } catch (e: Throwable) {
        logError(Exception("Could not load $resource", e), this)
        null
    }

    private val advances = font?.let { GLYPHS.associateWith { char -> advanceOf(it, char) } }.orEmpty()
    private val capHeight = font?.createGlyphVector(RENDER_CONTEXT, "H")?.visualBounds?.height?.toFloat() ?: 0f
    private val atlases = mutableMapOf<Int, Atlas>()

    fun width(text: String): Float =
        if (canDraw(text)) text.sumOf { advances.getValue(it).toDouble() }.toFloat() else mc.font.width(text).toFloat()

    /** Splits the text into lines of at most [maxWidth], breaking between words. */
    fun wrap(text: String, maxWidth: Float): List<String> = text.lines().flatMap { paragraph ->
        val lines = mutableListOf("")
        paragraph.split(' ').forEach { word ->
            val extended = if (lines.last().isEmpty()) word else "${lines.last()} $word"
            if (lines.last().isEmpty() || width(extended) <= maxWidth) lines[lines.lastIndex] = extended
            else lines += word
        }
        lines
    }

    /** Draws one line of text, vertically centered in [LINE_HEIGHT] below [y]. */
    fun draw(canvas: Canvas, text: String, x: Float, y: Float, scale: Float, color: Color) {
        if (font == null || !canDraw(text)) return drawVanilla(canvas, text, x, y, scale, color)

        val pixelScale = scale * canvas.pixelsPerUnit
        val scaleStep = (pixelScale * SCALE_STEPS).roundToInt().coerceAtLeast(1)
        val atlas = atlases.getOrPut(scaleStep) { Atlas(font.deriveFont(FONT_SIZE * scaleStep / SCALE_STEPS)) }
        val baseline = canvas.toPixels(y + (LINE_HEIGHT + capHeight) / 2 * scale)
        val colors = CornerColors(color)
        var penX = x * canvas.pixelsPerUnit
        val quads = text.mapNotNull { char ->
            val glyphX = penX.roundToInt()
            penX += advances.getValue(char) * pixelScale
            if (char.isWhitespace()) null else atlas.quad(char, glyphX, baseline, colors)
        }
        canvas.drawQuads(atlas.texture, quads)
    }

    private fun drawVanilla(canvas: Canvas, text: String, x: Float, y: Float, scale: Float, color: Color) {
        val top = y + (LINE_HEIGHT - VANILLA_CAP_HEIGHT) / 2 * scale
        renderString(canvas.graphics, text, x * canvas.guiScale, top * canvas.guiScale, scale * canvas.guiScale, color.rgb, false)
    }

    private fun canDraw(text: String) = text.all { it in advances }

    private class Atlas(font: Font) {
        private val metrics = font.getLineMetrics(GLYPHS, RENDER_CONTEXT)
        private val ascent = ceil(metrics.ascent).toInt() + CELL_PADDING
        private val cellHeight = ascent + ceil(metrics.descent).toInt() + CELL_PADDING
        private val cellWidth = ceil(GLYPHS.maxOf { advanceOf(font, it) }).toInt() + 2 * CELL_PADDING
        private val width = COLUMNS * cellWidth
        private val height = (GLYPHS.length + COLUMNS - 1) / COLUMNS * cellHeight
        private val cells = GLYPHS.withIndex().associate { (index, char) ->
            char to Pair(index % COLUMNS * cellWidth, index / COLUMNS * cellHeight)
        }
        val texture = rasterize(font).toTexture("font ${font.fontName} ${font.size2D}")

        fun quad(char: Char, penX: Int, baseline: Int, colors: CornerColors): Quad {
            val (cellX, cellY) = cells.getValue(char)
            val left = penX - CELL_PADDING
            val top = baseline - ascent
            return Quad(
                left, top, left + cellWidth, top + cellHeight,
                cellX / width.toFloat(), cellY / height.toFloat(),
                (cellX + cellWidth) / width.toFloat(), (cellY + cellHeight) / height.toFloat(),
                colors
            )
        }

        private fun rasterize(font: Font): BufferedImage {
            val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
            val graphics = image.createGraphics()
            graphics.font = font
            graphics.color = Color.WHITE
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
            cells.forEach { (char, cell) ->
                val x = cell.first + CELL_PADDING
                val baseline = cell.second + ascent
                if (char == SEARCH_ICON) drawMagnifier(graphics, x.toFloat(), baseline.toFloat(), font.size2D)
                else graphics.drawString(char.toString(), x, baseline)
            }
            graphics.dispose()
            return image
        }

        private fun drawMagnifier(graphics: Graphics2D, x: Float, baseline: Float, size: Float) {
            val top = baseline - size * 0.76f
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
            graphics.stroke = BasicStroke(size * 0.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
            graphics.draw(Ellipse2D.Float(x + size * 0.06f, top + size * 0.06f, size * 0.5f, size * 0.5f))
            graphics.draw(Line2D.Float(x + size * 0.49f, top + size * 0.49f, x + size * 0.72f, top + size * 0.72f))
        }
    }

    companion object {
        const val SEARCH_ICON = '\uE000'
        const val LINE_HEIGHT = 10f

        private const val FONT_SIZE = 10.35f
        private const val VANILLA_CAP_HEIGHT = 7f
        private const val SCALE_STEPS = 16f
        private const val COLUMNS = 16
        private const val CELL_PADDING = 2

        private val GLYPHS = ((' '..'~') + ('\u00A0'..'\u00FF') + "★☆▶◀▼–—…•$SEARCH_ICON".toList()).joinToString("")
        private val RENDER_CONTEXT = FontRenderContext(null, true, true)

        val REGULAR by lazy { SmoothFont("/assets/vexo/fonts/Inter-Medium.ttf") }
        val BOLD by lazy { SmoothFont("/assets/vexo/fonts/Inter-SemiBold.ttf") }

        private fun advanceOf(font: Font, char: Char): Float =
            if (char == SEARCH_ICON) font.size2D * 0.8f
            else font.createGlyphVector(RENDER_CONTEXT, char.toString()).getGlyphMetrics(0).advanceX
    }
}
