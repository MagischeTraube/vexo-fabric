package xyz.vexo.hud

import gg.essential.elementa.ElementaVersion
import gg.essential.elementa.WindowScreen
import gg.essential.elementa.components.*
import gg.essential.elementa.constraints.*
import gg.essential.elementa.dsl.*
import gg.essential.elementa.effects.OutlineEffect
import gg.essential.elementa.renderer.ElementaExtractor
import gg.essential.universal.UKeyboard
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.minecraft.client.gui.GuiGraphicsExtractor
import xyz.vexo.Vexo.mc
import xyz.vexo.clickgui.components.ClickGuiColor
import xyz.vexo.config.impl.HudSetting
import xyz.vexo.config.ConfigManager
import xyz.vexo.utils.renderString
import xyz.vexo.utils.runAfterClientTicks
import java.awt.Color
import kotlin.math.roundToInt

/**
 * GUI for moving, scaling, and positioning active HUD elements.
 * Shows all HUDs that are currently active (module enabled + dependsOn conditions met).
 */
class MoveActiveHudsGui : WindowScreen(ElementaVersion.V10) {
    private val hudComponents = mutableMapOf<HudSetting, DraggableHudComponent>()

    init {
        setupUI()
        window.onKeyType { charTyped, keyCode ->
            if (keyCode == UKeyboard.KEY_ESCAPE) {
                mc.execute {
                    runAfterClientTicks(1) {
                        displayScreen(null)
                    }
                }
            }
        }
    }

    override fun initScreen(width: Int, height: Int) {
        super.initScreen(width, height)
        ScreenEvents.afterExtract(this).register { _, graphics, _, _, _ ->
            hudComponents.values.forEach { it.renderTexts(graphics) }
        }
    }

    private fun setupUI() {
        UIContainer().constrain {
            x = CenterConstraint()
            y = 10.pixels()
            width = ChildBasedSizeConstraint()
            height = ChildBasedSizeConstraint()
        }.apply {
            UIText("Move HUD Elements - Drag to reposition").constrain {
                textScale = 1.5.pixels()
            }.setColor(ClickGuiColor.ACCENT_COLOR) childOf this
        } childOf window

        UIText("Press ESC to save and exit").constrain {
            x = CenterConstraint()
            y = 35.pixels()
            textScale = 1.pixels()
        }.setColor(ClickGuiColor.GRAY_TEXT_COLOR) childOf window

        val activeHuds = HudManager.getActiveHuds()

        if (activeHuds.isEmpty()) {
            UIText("No active HUDs found").constrain {
                x = CenterConstraint()
                y = CenterConstraint()
                textScale = 1.2.pixels()
            }.setColor(ClickGuiColor.GRAY_TEXT_COLOR) childOf window
        } else {
            activeHuds.forEach { hudSetting ->
                val hudComponent = DraggableHudComponent(hudSetting)
                hudComponents[hudSetting] = hudComponent
                hudComponent childOf window
            }
        }
    }

    private class HudText(private val content: String) : UIText(content) {
        override fun extractComponent(extractor: ElementaExtractor) = Unit

        fun render(graphics: GuiGraphicsExtractor) {
            val pixelsPerUnit = mc.window.guiScale.toFloat()
            renderString(
                graphics,
                content,
                (getLeft() * pixelsPerUnit).roundToInt() / pixelsPerUnit,
                (getTop() * pixelsPerUnit).roundToInt() / pixelsPerUnit,
                getTextScale(),
                getColor().rgb
            )
        }
    }

    /**
     * Draggable component that represents a HUD element.
     */
    private inner class DraggableHudComponent(val hudSetting: HudSetting) : UIContainer() {
        private val hudElement = hudSetting.getCurrentValue()
        private var isDragging = false
        private var dragOffsetX = 0f
        private var dragOffsetY = 0f
        private val texts: List<HudText>

        init {
            constrain {
                x = (hudElement.x - PADDING_X).pixels()
                y = (hudElement.y - PADDING_Y).pixels()
                width = ChildBasedRangeConstraint() + 10.pixels()
                height = ChildBasedRangeConstraint() + 6.pixels()
            }

            val segments = hudElement.preview?.map { it to Color(it.color) }
                ?: hudElement.text.split('\n').mapIndexed { i, line ->
                    PreviewSegment(line, 0, i * LINE_HEIGHT, 0) to ClickGuiColor.WHITE_TEXT_COLOR
                }
            texts = segments.map { (segment, color) ->
                HudText(segment.text).constrain {
                    x = (PADDING_X + segment.x * hudElement.scale).pixels()
                    y = (PADDING_Y + segment.y * hudElement.scale).pixels()
                    textScale = hudElement.scale.pixels()
                }.apply { setColor(color) } childOf this
            }

            enableEffect(OutlineEffect(ClickGuiColor.ACCENT_COLOR, 1f))

            onMouseClick { event ->
                isDragging = true
                dragOffsetX = event.relativeX
                dragOffsetY = event.relativeY
            }


            onMouseRelease {
                isDragging = false
            }

            onMouseDrag { mouseX, mouseY, _ ->
                if (!isDragging) return@onMouseDrag

                val newX = mouseX - dragOffsetX + getLeft()
                val newY = mouseY - dragOffsetY + getTop()

                val newXClamped = newX.coerceIn(-PADDING_X.toFloat(), window.getWidth() - getWidth())
                val newYClamped = newY.coerceIn(-PADDING_Y.toFloat(), window.getHeight() - getHeight())

                setX(newXClamped.pixels())
                setY(newYClamped.pixels())
            }


            onMouseScroll { event ->
                val delta = if (event.delta > 0) 0.1f else -0.1f

                hudElement.scale = (hudElement.scale + delta).coerceAtLeast(0.1f)

                texts.forEachIndexed { i, text ->
                    val segment = segments[i].first
                    text.setTextScale(hudElement.scale.pixels())
                    text.setX((PADDING_X + segment.x * hudElement.scale).pixels())
                    text.setY((PADDING_Y + segment.y * hudElement.scale).pixels())
                }
            }

        }

        fun renderTexts(graphics: GuiGraphicsExtractor) = texts.forEach { it.render(graphics) }

        /**
         * Saves the current position back to the HUD setting.
         */
        fun savePosition() {
            // The container is larger than the HUD by the padding, so the HUD itself sits inside it
            val xPos = (getLeft() + PADDING_X).roundToInt()
            val yPos = (getTop() + PADDING_Y).roundToInt()
            hudSetting.setPos(xPos, yPos)
        }
    }

    override fun onScreenClose() {
        hudComponents.forEach { (hudSetting, component) ->
            component.savePosition()
        }
        ConfigManager.save()
    }

    override fun isPauseScreen(): Boolean = false

    private companion object {
        const val LINE_HEIGHT = 9
        const val PADDING_X = 5
        const val PADDING_Y = 3
    }
}