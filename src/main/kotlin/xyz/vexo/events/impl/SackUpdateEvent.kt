package xyz.vexo.events.impl

import xyz.vexo.events.Event

/**
 * Represents a change to the playes sack.
 *
 * @property delta The amount of items changed (positive for added, negative for removed).
 * @property itemName The name of the item that was changed.
 * @property sacks The sacks that the item was changed in.
 */
data class SackChange(
    val delta: Int,
    val itemName: String,
    val sacks: List<String>
)

/**
 * Event fired when the players sack is updated.
 *
 * @property changes List of changes to the sack inventory.
 * @property otherItemsAdded Whether other items were added to the sack.
 * @property otherItemsRemoved Whether other items were removed from the sack.
 */
class SackUpdateEvent(
    val changes: List<SackChange>,
    val otherItemsAdded: Boolean,
    val otherItemsRemoved: Boolean
) : Event()