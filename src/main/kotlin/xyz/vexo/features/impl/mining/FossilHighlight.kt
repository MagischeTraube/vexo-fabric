package xyz.vexo.features.impl.mining

import java.awt.Color
import xyz.vexo.config.impl.ColorSetting
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.HudRenderEvent
import xyz.vexo.events.impl.WorldRenderEvent
import xyz.vexo.features.Module
import xyz.vexo.utils.FossilData
import xyz.vexo.utils.drawShapeOutline
import xyz.vexo.utils.renderWorldText

object FossilHighlight : Module(
    name = "Fossil Highlight",
    description = "Highlights the fossil blocks in the mineshaft"
) {
    private val fossilColor by ColorSetting(
        name = "Fossil Color",
        default = Color(255, 215, 0, 255)
    )

    @EventHandler
    fun onWorldRender(event: WorldRenderEvent) {
        event.context.drawShapeOutline(FossilData.outline, fossilColor, fossilColor.alpha)
    }

    @EventHandler
    fun onHud(event: HudRenderEvent) {
        val fossil = FossilData.active ?: return
        if (FossilData.presentCount == 0) return

        event.renderWorldText(event.context, fossil.center, "Fossil", 1.5f, fossilColor.rgb, yOffset = -10f)
        event.renderWorldText(event.context, fossil.center, "${FossilData.presentCount}/${FossilData.totalCount}", 1.0f, yOffset = 4f)
    }
}