package xyz.vexo.events.impl

import xyz.vexo.events.CancellableEvent

/**
 * Event fired when an action bar message is received from the server.
 *
 * @param text The original message, including formatting.
 * @param unformattedText The message without formatting.
 */
class ActionBarEvent(
    val text: String,
    val unformattedText: String
) : CancellableEvent()