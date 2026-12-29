package xyz.vexo.features.impl.mining

import java.awt.Color
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.ItemStack
import xyz.vexo.config.impl.ColorSetting
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.SlotGuiRenderEvent
import xyz.vexo.features.Module
import xyz.vexo.utils.removeFormatting

object CommissionHighlight : Module(
    name = "Commission Highlight",
    description = "Highlights completed commissions in the Commissions menu"
) {
    private const val MENU_TITLE = "Commissions"
    private const val COMPLETED = "COMPLETED"

    private val completedColor by ColorSetting(
        name = "Completed Color",
        default = Color(85, 255, 85, 150)
    )

    @EventHandler
    fun onSlotGuiRender(event: SlotGuiRenderEvent) {
        if (event.screen.title.string.removeFormatting().trim() != MENU_TITLE) return
        val slot = event.slot
        if (!isCompleted(slot.item)) return
        event.context.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, completedColor.rgb)
    }

    private fun isCompleted(stack: ItemStack): Boolean =
        stack.get(DataComponents.LORE)?.lines().orEmpty().any { COMPLETED in it.string }
}
