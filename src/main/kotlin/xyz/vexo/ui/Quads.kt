package xyz.vexo.ui

import com.mojang.blaze3d.platform.NativeImage
import com.mojang.blaze3d.vertex.VertexConsumer
import java.awt.Color
import java.awt.image.BufferedImage
import net.minecraft.client.gui.navigation.ScreenRectangle
import net.minecraft.client.gui.render.TextureSetup
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.state.gui.GuiElementRenderState
import net.minecraft.client.renderer.texture.AbstractTexture
import net.minecraft.client.renderer.texture.DynamicTexture
import org.joml.Matrix3x2f

class CornerColors(val topLeft: Color, val topRight: Color, val bottomLeft: Color, val bottomRight: Color) {
    constructor(color: Color) : this(color, color, color, color)

    val invisible get() = listOf(topLeft, topRight, bottomLeft, bottomRight).all { it.alpha == 0 }

    companion object {
        fun horizontal(left: Color, right: Color) = CornerColors(left, right, left, right)
        fun vertical(top: Color, bottom: Color) = CornerColors(top, top, bottom, bottom)
    }
}

internal class Quad(
    val x0: Int, val y0: Int, val x1: Int, val y1: Int,
    val u0: Float, val v0: Float, val u1: Float, val v1: Float,
    val colors: CornerColors
)

/** Draws all quads as one GUI element, as Minecraft puts overlapping elements on separate layers. */
internal class QuadsRenderState(
    texture: AbstractTexture,
    private val quads: List<Quad>,
    private val pose: Matrix3x2f,
    private val scissor: ScreenRectangle?
) : GuiElementRenderState {
    private val textureSetup = TextureSetup.singleTexture(texture.textureView, texture.sampler)
    private val bounds = findBounds()

    override fun buildVertices(vertexConsumer: VertexConsumer) = quads.forEach { quad ->
        fun vertex(x: Int, y: Int, u: Float, v: Float, color: Color) {
            vertexConsumer.addVertexWith2DPose(pose, x.toFloat(), y.toFloat()).setUv(u, v).setColor(color.rgb)
        }
        with(quad) {
            vertex(x0, y0, u0, v0, colors.topLeft)
            vertex(x0, y1, u0, v1, colors.bottomLeft)
            vertex(x1, y1, u1, v1, colors.bottomRight)
            vertex(x1, y0, u1, v0, colors.topRight)
        }
    }

    override fun pipeline() = RenderPipelines.GUI_TEXTURED
    override fun textureSetup() = textureSetup
    override fun scissorArea() = scissor
    override fun bounds() = bounds

    private fun findBounds(): ScreenRectangle? {
        val x = quads.minOf { it.x0 }
        val y = quads.minOf { it.y0 }
        val area = ScreenRectangle(x, y, quads.maxOf { it.x1 } - x, quads.maxOf { it.y1 } - y).transformMaxBounds(pose)
        return if (scissor == null) area else scissor.intersection(area)
    }
}

internal fun BufferedImage.toTexture(name: String): AbstractTexture {
    val pixels = NativeImage(width, height, false)
    for (y in 0 until height) for (x in 0 until width) pixels.setPixel(x, y, getRGB(x, y))
    return DynamicTexture({ "Vexo $name" }, pixels)
}
