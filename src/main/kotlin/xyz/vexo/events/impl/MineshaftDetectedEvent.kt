package xyz.vexo.events.impl

import xyz.vexo.events.Event
import xyz.vexo.utils.MineshaftType

/**
 * Event fired on the client thread once the type of the current mineshaft is known.
 *
 * @param type The type of the mineshaft
 */
class MineshaftDetectedEvent(
    val type: MineshaftType
) : Event()
