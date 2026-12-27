package xyz.vexo.features.impl.misc.inventorypresets

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.world.item.ItemStack
import xyz.vexo.Vexo.mc
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.clickgui.theme.Theme.withAlpha
import xyz.vexo.features.impl.misc.InventoryPresets.HOTBAR_MENU_SLOT_START
import xyz.vexo.ui.Canvas
import xyz.vexo.ui.Direction
import xyz.vexo.ui.Element
import xyz.vexo.ui.Size
import xyz.vexo.ui.Text
import xyz.vexo.ui.column
import xyz.vexo.ui.insets
import xyz.vexo.ui.row
import xyz.vexo.ui.stack
import xyz.vexo.ui.units
import xyz.vexo.utils.drawLine2D

/** The player's inventory, in which slots are connected to hotbar slots by clicking both. */
class SlotBindEditor(
    private val group: PresetGroup<Int>,
    private val preset: Preset<Int>
) : Element(Direction.COLUMN) {
    private val slots = mutableMapOf<Int, SlotElement>()
    private var selectedSlot: Int? = null

    init {
        width = Size.Fill
        padding = insets(vertical = 8)
        gap = 8f
        +Text(color = Theme::textMuted) {
            when (selectedSlot?.let(::isHotbar)) {
                null -> "Click a slot and a hotbar slot to connect them, right click to disconnect"
                true -> "Now click the slot to connect with this hotbar slot"
                false -> "Now click a hotbar slot"
            }
        }
        +stack {
            width = Size.Fill
            +column {
                gap = 7f
                +createSlotRow(ARMOR_SLOTS + OFFHAND_SLOT)
                +column {
                    gap = SLOT_GAP
                    MAIN_SLOTS.chunked(9).forEach { +createSlotRow(it) }
                }
                +createSlotRow(HOTBAR_SLOTS)
            }
        }
        +ConnectionLines()
    }

    private fun createSlotRow(menuSlots: Iterable<Int>) = row {
        gap = SLOT_GAP
        menuSlots.forEach { menuSlot -> +SlotElement(menuSlot).also { slots[menuSlot] = it } }
    }

    private fun onSlotClick(slot: Int, button: Int) {
        val previous = selectedSlot
        selectedSlot = null
        when {
            button == InputConstants.MOUSE_BUTTON_RIGHT -> disconnect(slot)
            previous == null || isHotbar(previous) == isHotbar(slot) -> selectedSlot = slot.takeIf { it != previous }
            isHotbar(slot) -> connect(previous, slot)
            else -> connect(slot, previous)
        }
    }

    private fun connect(slot: Int, hotbarSlot: Int) =
        group.update { preset.binds[slot] = hotbarSlot - HOTBAR_MENU_SLOT_START }

    private fun disconnect(slot: Int) = group.update { connectionsOf(slot).forEach { preset.binds.remove(it.key) } }

    private fun connectionsOf(slot: Int) =
        preset.binds.entries.filter { it.key == slot || it.value + HOTBAR_MENU_SLOT_START == slot }

    private fun isHotbar(slot: Int) = slot in HOTBAR_SLOTS

    private inner class SlotElement(private val menuSlot: Int) : Element() {
        init {
            width = SLOT_SIZE.units
            height = SLOT_SIZE.units
            background(3, { if (selectedSlot == menuSlot) Theme.accent() else Theme.accent().withAlpha(0) }) {
                when {
                    connectionsOf(menuSlot).isNotEmpty() -> Theme.navButtonSelected()
                    hovered -> Theme.navButtonHover()
                    else -> Theme.navButton()
                }
            }
            onClick = { onSlotClick(menuSlot, it) }
        }

        override fun drawContent(canvas: Canvas) {
            val item = mc.player?.inventoryMenu?.slots?.getOrNull(menuSlot)?.item ?: ItemStack.EMPTY
            val inset = (SLOT_SIZE - ITEM_SIZE) / 2
            if (!item.isEmpty) canvas.item(item, left + inset, top + inset, ITEM_SIZE)
        }
    }

    /** Has no size of its own, so it does not catch the clicks for the slots below it. */
    private inner class ConnectionLines : Element() {
        override fun drawContent(canvas: Canvas) = preset.binds.forEach { (slot, hotbarIndex) ->
            val from = slots[slot] ?: return@forEach
            val to = slots[hotbarIndex + HOTBAR_MENU_SLOT_START] ?: return@forEach
            val color = if (from.hovered || to.hovered) Theme.accentText() else Theme.accent().withAlpha(150)
            drawLine2D(
                canvas.graphics,
                (from.left + SLOT_SIZE / 2) * canvas.guiScale, (from.top + SLOT_SIZE / 2) * canvas.guiScale,
                (to.left + SLOT_SIZE / 2) * canvas.guiScale, (to.top + SLOT_SIZE / 2) * canvas.guiScale,
                color.rgb, 2f
            )
        }
    }

    private companion object {
        const val SLOT_SIZE = 24f
        const val SLOT_GAP = 3f
        const val ITEM_SIZE = 18f
        const val OFFHAND_SLOT = 45
        val ARMOR_SLOTS = 5..8
        val MAIN_SLOTS = 9..35
        val HOTBAR_SLOTS = HOTBAR_MENU_SLOT_START until HOTBAR_MENU_SLOT_START + 9
    }
}
