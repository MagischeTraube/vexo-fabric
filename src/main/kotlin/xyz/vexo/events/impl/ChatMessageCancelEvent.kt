package xyz.vexo.events.impl

import xyz.vexo.events.CancellableEvent

/**
 * Event fired after a chat message has been processed.
 *
 * Cancelling this event prevents the message from being displayed in chat.
 *
 * @param message The original message, including formatting.
 * @param unformattedMessage The message without formatting.
 */
class ChatMessageCancelEvent(
    val message: String,
    val unformattedMessage: String
) : CancellableEvent()