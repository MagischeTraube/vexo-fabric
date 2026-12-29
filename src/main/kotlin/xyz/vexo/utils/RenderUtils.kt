package xyz.vexo.utils

import java.awt.Color
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.AABB
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.minecraft.client.renderer.state.gui.GuiTextRenderState
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.network.chat.Component
import net.minecraft.util.ARGB
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.BooleanOp
import net.minecraft.world.phys.shapes.Shapes
import net.minecraft.world.phys.shapes.VoxelShape
import org.joml.Matrix3x2f
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.world.inventory.Slot
import xyz.vexo.config.impl.SelectorOption
import xyz.vexo.Vexo.mc
import xyz.vexo.events.impl.HudRenderEvent
import xyz.vexo.mixin.AbstractContainerScreenAccessor

enum class LabelPosition { ABOVE, BELOW, LEFT, RIGHT, ON_ITEM }

/** Where [renderSidePanel] puts its panel, [AUTO] is right of the GUI, or left if it does not fit there. */
enum class PanelSide(override val displayName: String) : SelectorOption {
    RIGHT("Right"),
    LEFT("Left"),
    AUTO("Auto")
}

// Other mods can strip formatting codes in Font.width(String), but not in the sequence that is drawn.
fun renderedWidth(text: String): Int = mc.font.width(Component.literal(text).visualOrderText)

/**
 * Renders a string with transformation support
 *
 * @param context The GUI graphics context
 * @param text The text to render
 * @param x The x position
 * @param y The y position
 * @param scale The scale factor
 * @param color The default text color
 */
fun renderString(
    context: GuiGraphicsExtractor,
    text: String,
    x: Float,
    y: Float,
    scale: Float,
    color: Int = 0xFFFFFFFF.toInt(),
    shadow: Boolean = true
) {
    context.pose().pushMatrix()

    context.pose().translate(x, y)
    context.pose().scale(scale, scale)

    val mat = Matrix3x2f(context.pose())

    val comp = Component.literal(text)

    context.guiRenderState.addText(
        GuiTextRenderState(
            mc.font,
            comp.visualOrderText,
            mat,
            0,
            0,
            color,
            0,
            shadow,
            true,
            context.scissorStack.peek()
        )
    )

    context.pose().popMatrix()
}

/**
 * Draws translucent tints over highlighted slots in a GUI.
 *
 * @param context the GUI graphics context
 * @param screen the GUI whose slots are rendered
 * @param highlights mapping of slot to RGBA tint color
 */
fun renderSlotHighlights(
    context: GuiGraphicsExtractor,
    screen: AbstractContainerScreen<*>,
    highlights: Map<Slot, Int>
) {
    val accessor = screen as AbstractContainerScreenAccessor
    val leftPos = accessor.vexoLeftPos()
    val topPos = accessor.vexoTopPos()

    for ((slot, color) in highlights) {
        val x = leftPos + slot.x
        val y = topPos + slot.y
        context.fill(x, y, x + 16, y + 16, color)
    }
}

/**
 * Renders a short text label anchored to a container slot.
 *
 * @param context The GUI graphics context
 * @param leftPos The left position of the container GUI
 * @param topPos The top position of the container GUI
 * @param slot The slot the label is anchored to
 * @param text The text to render
 * @param position The position of the label relative to the slot
 * @param color The text color
 * @param scale The scale factor of the label
 */
fun renderSlotLabel(
    context: GuiGraphicsExtractor,
    leftPos: Int,
    topPos: Int,
    slot: Slot,
    text: String,
    position: LabelPosition,
    color: Int,
    scale: Float = 0.8f
) {
    val x = leftPos + slot.x
    val y = topPos + slot.y
    val comp = Component.literal(text)
    val halfW = (mc.font.width(comp) * scale / 2f).toInt()

    val (tx, ty) = when (position) {
        LabelPosition.BELOW -> (x + 8) to (y + 18)
        LabelPosition.ABOVE -> (x + 8) to (y - 10)
        LabelPosition.ON_ITEM -> (x + 8) to (y + 8)
        LabelPosition.LEFT -> (x - 3 - halfW) to (y + 8)
        LabelPosition.RIGHT -> (x + 19 + halfW) to (y + 8)
    }

    val pose = context.pose()
    pose.pushMatrix()
    pose.translate(tx.toFloat(), ty.toFloat())
    pose.scale(scale, scale)
    context.text(mc.font, comp, -mc.font.width(comp) / 2, 0, color)
    pose.popMatrix()
}

/**
 * Renders a semi-transparent side panel containing multiple lines of text.
 *
 * The panel is positioned next to the container GUI.
 *
 * @param context The GUI graphics context
 * @param leftPos The left position of the container GUI
 * @param topPos The top position of the container GUI
 * @param imageWidth The width of the container GUI
 * @param screenWidth The width of the screen
 * @param lines The text lines to display in the panel
 * @param side The side of the GUI the panel is on
 */
fun renderSidePanel(
    context: GuiGraphicsExtractor,
    leftPos: Int,
    topPos: Int,
    imageWidth: Int,
    screenWidth: Int,
    lines: List<Component>,
    side: PanelSide
) {
    if (lines.isEmpty()) return
    val width = lines.maxOf { mc.font.width(it) } + 8
    val lineH = mc.font.lineHeight + 2
    val height = lines.size * lineH + 4

    val rightX = leftPos + imageWidth + 4
    val leftX = leftPos - width - 4
    val x = when (side) {
        PanelSide.LEFT -> leftX
        PanelSide.RIGHT -> rightX
        PanelSide.AUTO -> if (rightX + width > screenWidth) leftX else rightX
    }
    val y = topPos

    context.fill(x, y, x + width, y + height, 0xD0000000.toInt())
    var ty = y + 3
    for (line in lines) {
        context.text(mc.font, line, x + 4, ty, 0xFFFFFFFF.toInt())
        ty += lineH
    }
}

/**
 * Draws a straight line between two points in GUI (screen) space.
 *
 * @param context The GUI graphics context
 * @param x1 Start X
 * @param y1 Start Y
 * @param x2 End X
 * @param y2 End Y
 * @param color The line color (ARGB, e.g. from [xyz.vexo.config.impl.ColorSetting.getRGBA])
 * @param width The line thickness in pixels
 */
fun drawLine2D(
    context: GuiGraphicsExtractor,
    x1: Float,
    y1: Float,
    x2: Float,
    y2: Float,
    color: Int,
    width: Float
) {
    val dx = x2 - x1
    val dy = y2 - y1
    val length = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
    if (length <= 0f) return

    val angle = Math.atan2(dy.toDouble(), dx.toDouble()).toFloat()
    val half = (width / 2f).coerceAtLeast(0.5f)

    context.pose().pushMatrix()
    context.pose().translate(x1, y1)
    context.pose().rotate(angle)

    context.fill(0, -half.toInt(), length.toInt(), half.toInt().coerceAtLeast(1), color)

    context.pose().popMatrix()
}

/**
 * Projects a world position to GUI scaled screen coordinates, using the camera of the current frame.
 *
 * @param point The world position
 * @return The screen position, or null if the point is behind the camera or off screen
 */
fun worldToScreen(point: Vec3): Pair<Float, Float>? {
    val camera = mc.gameRenderer.mainCamera()
    if (point.subtract(camera.position()).toVector3f().dot(camera.forwardVector()) <= 0.05f) return null

    val ndc = mc.gameRenderer.projectPointToScreen(point)
    if (ndc.x !in -1.2..1.2 || ndc.y !in -1.2..1.2) return null

    val screenX = (ndc.x * 0.5 + 0.5) * mc.window.guiScaledWidth
    val screenY = (0.5 - ndc.y * 0.5) * mc.window.guiScaledHeight
    return screenX.toFloat() to screenY.toFloat()
}

/**
 * Renders a horizontally centered text label at a world position (visible through walls,
 * since it is drawn on the HUD).
 *
 * @param context The GUI graphics context
 * @param pos The world position the label is anchored to
 * @param text The text to render
 * @param scale The scale factor
 * @param color The text color
 * @param yOffset Vertical pixel offset from the projected position
 */
fun HudRenderEvent.renderWorldText(
    context: GuiGraphicsExtractor,
    pos: Vec3,
    text: String,
    scale: Float,
    color: Int = 0xFFFFFFFF.toInt(),
    yOffset: Float = 0f
) {
    val (sx, sy) = worldToScreen(pos) ?: return
    renderString(context, text, sx - renderedWidth(text) * scale / 2f, sy + yOffset, scale, color)
}

/**
 * Merges block shapes into a single world space shape. Faces shared by neighbouring blocks
 * disappear, so [drawShapeOutline] draws one connected outline around them.
 *
 * Merging is expensive compared to drawing, so cache the result.
 *
 * @param blocks Block position -> shape of that block (relative to the block)
 * @return The merged shape
 */
fun mergeBlockShapes(blocks: Map<BlockPos, VoxelShape>): VoxelShape =
    blocks.entries.fold(Shapes.empty()) { merged, (pos, shape) ->
        Shapes.joinUnoptimized(merged, shape.move(pos), BooleanOp.OR)
    }

/**
 * Creates an AABB from two block positions
 *
 * @param from The first block position
 * @param to The second block position
 * @return The AABB
 */
fun blockBox(from: BlockPos, to: BlockPos): AABB = AABB(
    minOf(from.x, to.x).toDouble(), minOf(from.y, to.y).toDouble(), minOf(from.z, to.z).toDouble(),
    maxOf(from.x, to.x) + 1.0, maxOf(from.y, to.y) + 1.0, maxOf(from.z, to.z) + 1.0
)


/**
 * Draws the outline of a shape using the world render context
 *
 * @param shape The shape in world space
 * @param color The color to use for the outline
 * @param alpha The alpha value (0-255) (default: 255)
 * @param width The line width (default: 3)
 */
fun LevelRenderContext.drawShapeOutline(
    shape: VoxelShape,
    color: Color,
    alpha: Int = 255,
    width: Float = 3f
) {
    if (shape.isEmpty || alpha <= 0) return

    val poseStack = poseStack()
    val cam = levelState().cameraRenderState.pos
    val renderType = if (alpha == 255) RenderTypes.lines() else RenderTypes.linesTranslucentNoDepthWrite()

    poseStack.pushPose()
    poseStack.translate(-cam.x, -cam.y, -cam.z)
    submitNodeCollector().submitShapeOutline(poseStack, shape, renderType, ARGB.color(alpha, color.rgb), width, false)
    poseStack.popPose()
}

/**
 * Draws the outline of an AABB using the world render context
 *
 * @param box The AABB in world space
 * @param color The color to use for the outline
 * @param alpha The alpha value (0-255) (default: 255)
 * @param width The line width (default: 3)
 */
fun LevelRenderContext.drawBoxOutline(box: AABB, color: Color, alpha: Int = 255, width: Float = 3f) =
    drawShapeOutline(Shapes.create(box.inflate(0.002)), color, alpha, width)

/**
 * Draws a filled AABB using the world render context, hidden behind blocks
 *
 * @param box The AABB in world space
 * @param color The fill color
 * @param alpha The alpha value (0-255)
 */
fun LevelRenderContext.drawFilledBox(box: AABB, color: Color, alpha: Int) {
    if (alpha <= 0) return

    val poseStack = poseStack()
    val cam = levelState().cameraRenderState.pos
    val visibleBox = box.inflate(0.01).move(-cam.x, -cam.y, -cam.z)
    val argb = ARGB.color(alpha, color.rgb)

    submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.debugQuads()) { pose, buffer ->
        buffer.boxFaces(pose, visibleBox, argb)
    }
}

private fun VertexConsumer.boxFaces(pose: PoseStack.Pose, box: AABB, argb: Int) {
    val x0 = box.minX.toFloat()
    val y0 = box.minY.toFloat()
    val z0 = box.minZ.toFloat()
    val x1 = box.maxX.toFloat()
    val y1 = box.maxY.toFloat()
    val z1 = box.maxZ.toFloat()

    fun vertex(x: Float, y: Float, z: Float) {
        addVertex(pose, x, y, z).setColor(argb)
    }

    for (y in floatArrayOf(y0, y1)) {
        vertex(x0, y, z0); vertex(x0, y, z1); vertex(x1, y, z1); vertex(x1, y, z0)
    }
    for (z in floatArrayOf(z0, z1)) {
        vertex(x0, y0, z); vertex(x0, y1, z); vertex(x1, y1, z); vertex(x1, y0, z)
    }
    for (x in floatArrayOf(x0, x1)) {
        vertex(x, y0, z0); vertex(x, y1, z0); vertex(x, y1, z1); vertex(x, y0, z1)
    }
}

/**
 * Draws a horizontal circle outline (flat on the XZ plane)
 *
 * @param center The center of the circle in world space
 * @param radius The radius in blocks
 * @param color The color of the outline
 * @param alpha The alpha value (0-255) (default: 255)
 * @param segments How many line segments make up the circle
 * @param width The line width
 */
fun LevelRenderContext.drawCircle(
    center: Vec3,
    radius: Double,
    color: Color,
    alpha: Int = 255,
    segments: Int = 72,
    width: Double = 1.0
) {
    if (segments < 3 || radius <= 0.0) return

    val poseStack = poseStack()
    val collector = submitNodeCollector()

    val cam = levelState().cameraRenderState.pos

    val cx = center.x - cam.x
    val cy = center.y - cam.y
    val cz = center.z - cam.z

    val step = Math.PI * 2.0 / segments

    poseStack.pushPose()

    collector.submitCustomGeometry(
        poseStack,
        RenderTypes.lines()
    ) { pose, buffer ->

        val r = color.red
        val g = color.green
        val b = color.blue

        val lineWidth = (width * 2.0).toFloat()

        for (i in 0 until segments) {
            val a0 = step * i
            val a1 = step * (i + 1)

            val x0 = (cx + Math.cos(a0) * radius).toFloat()
            val z0 = (cz + Math.sin(a0) * radius).toFloat()

            val x1 = (cx + Math.cos(a1) * radius).toFloat()
            val z1 = (cz + Math.sin(a1) * radius).toFloat()

            val nx = x1 - x0
            val nz = z1 - z0

            val len = Math.sqrt(
                (nx * nx + nz * nz).toDouble()
            ).toFloat().coerceAtLeast(1e-5f)

            buffer.lineVertex(pose, x0, cy.toFloat(), z0, r, g, b, alpha, nx / len, 0f, nz / len, lineWidth)
            buffer.lineVertex(pose, x1, cy.toFloat(), z1, r, g, b, alpha, nx / len, 0f, nz / len, lineWidth)
        }
    }

    poseStack.popPose()
}

/**
 * Draws a line vertex
 *
 * @param pose The pose stack pose
 * @param x The x position
 * @param y The y position
 * @param z The z position
 * @param r The red color value
 * @param g The green color value
 * @param b The blue color value
 * @param a The alpha value
 * @param nx The normal x value
 * @param ny The normal y value
 * @param nz The normal z value
 * @param width The line width
 */
private fun VertexConsumer.lineVertex(
    pose: PoseStack.Pose,
    x: Float,
    y: Float,
    z: Float,
    r: Int,
    g: Int,
    b: Int,
    a: Int,
    nx: Float,
    ny: Float,
    nz: Float,
    width: Float
) {
    addVertex(pose, x, y, z)
        .setColor(r, g, b, a)
        .setNormal(nx, ny, nz)
        .setLineWidth(width)
}