package xyz.vexo.events.impl

import net.minecraft.world.item.ItemStack
import xyz.vexo.events.Event

/**
 * Event fired when the player right-clicks with an item in the main hand, in the air or on a block.
 *
 * Fired at most once per client tick.
 *
 * @param stack A copy of the used item.
 */
class ItemUseEvent(val stack: ItemStack) : Event()