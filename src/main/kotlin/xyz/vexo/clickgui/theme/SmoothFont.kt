package xyz.vexo.clickgui.theme

import gg.essential.elementa.UIComponent
import gg.essential.elementa.constraints.ConstraintType
import gg.essential.elementa.constraints.resolution.ConstraintVisitor
import gg.essential.elementa.font.DefaultFonts
import gg.essential.elementa.font.FontProvider
import gg.essential.elementa.renderer.ElementaExtractor
import gg.essential.universal.UGraphics
import gg.essential.universal.render.UGpuSampler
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

/** Draws a TrueType font from glyph atlases rasterized at the exact on-screen size, so text stays sharp. */
class SmoothFont(resource: String) : FontProvider {

    override var cachedValue: FontProvider = this
    override var recalculate: Boolean = false
    override var constrainTo: UIComponent? = null

    private val font: Font = SmoothFont::class.java.getResourceAsStream(resource)
        .let { requireNotNull(it) { "Missing font $resource" } }
        .use { Font.createFont(Font.TRUETYPE_FONT, it) }
        .deriveFont(FONT_SIZE)

    private val advances = GLYPHS.associateWith { advanceOf(font, it) }
    private val capHeight = font.createGlyphVector(RENDER_CONTEXT, "H").visualBounds.height.toFloat()
    private val atlases = mutableMapOf<Int, Atlas>()

    override fun visitImpl(visitor: ConstraintVisitor, type: ConstraintType) = Unit

    override fun getStringWidth(string: String, pointSize: Float): Float =
        if (canDraw(string)) string.sumOf { advances.getValue(it).toDouble() }.toFloat()
        else FALLBACK.getStringWidth(string, pointSize)

    override fun getStringHeight(string: String, pointSize: Float): Float = LINE_HEIGHT

    override fun getBaseLineHeight(): Float = capHeight

    override fun getBelowLineHeight(): Float = DESCENT

    override fun getShadowHeight(): Float = 0f

    override fun extract(
        extractor: ElementaExtractor,
        string: String,
        color: Color,
        x: Int,
        y: Int,
        scale: Float,
        shadow: Boolean,
        shadowColor: Color?
    ) {
        if (!canDraw(string)) return FALLBACK.extract(extractor, string, color, x, y, scale, false, null)

        val scaleStep = (scale * SCALE_STEPS).roundToInt().coerceAtLeast(1)
        val atlas = atlases.getOrPut(scaleStep) { Atlas(font.deriveFont(FONT_SIZE * scaleStep / SCALE_STEPS)) }
        val baseline = y + (capHeight * scale).roundToInt()
        var penX = x.toFloat()
        string.forEach { char ->
            if (!char.isWhitespace()) atlas.draw(extractor, char, penX.roundToInt(), baseline, color)
            penX += advances.getValue(char) * scale
        }
    }

    private fun canDraw(string: String) = string.all { it in advances }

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
        private val texture = UGraphics.getTexture(rasterize(font))

        fun draw(extractor: ElementaExtractor, char: Char, penX: Int, baseline: Int, color: Color) {
            val (cellX, cellY) = cells.getValue(char)
            val left = penX - CELL_PADDING
            val top = baseline - ascent
            extractor.blit(
                left, top, left + cellWidth, top + cellHeight,
                cellX / width.toFloat(), cellY / height.toFloat(),
                (cellX + cellWidth) / width.toFloat(), (cellY + cellHeight) / height.toFloat(),
                texture.gpuTextureView, SAMPLER,
                textureContentImmutable = false, premultipliedAlpha = false, color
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

        private const val FONT_SIZE = 10.35f
        private const val LINE_HEIGHT = 10f
        private const val DESCENT = 2f
        private const val SCALE_STEPS = 16f
        private const val COLUMNS = 16
        private const val CELL_PADDING = 2

        private val FALLBACK: FontProvider = DefaultFonts.VANILLA_FONT_RENDERER
        private val GLYPHS = ((' '..'~') + ('\u00A0'..'\u00FF') + "★☆▶◀▼–—…•$SEARCH_ICON".toList()).joinToString("")
        private val RENDER_CONTEXT = FontRenderContext(null, true, true)
        private val SAMPLER = UGpuSampler(
            UGpuSampler.AddressMode.CLAMP_TO_EDGE,
            UGpuSampler.AddressMode.CLAMP_TO_EDGE,
            UGpuSampler.FilterMode.NEAREST,
            UGpuSampler.FilterMode.NEAREST,
            false
        )

        private fun advanceOf(font: Font, char: Char): Float =
            if (char == SEARCH_ICON) font.size2D * 0.8f
            else font.createGlyphVector(RENDER_CONTEXT, char.toString()).getGlyphMetrics(0).advanceX
    }
}
