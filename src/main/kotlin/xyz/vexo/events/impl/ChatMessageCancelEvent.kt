package xyz.vexo.events.impl

import net.minecraft.network.chat.Component
import xyz.vexo.events.CancellableEvent

/**
 * Event fired after a chat message has been processed.
 *
 * Cancelling this event prevents the message from being displayed in chat.
 *
 * @param message The original message, including formatting.
 * @param unformattedMessage The message without formatting.
 * @param component The original message with its colors, hover and click events.
 */
class ChatMessageCancelEvent(
    val message: String,
    val unformattedMessage: String,
    val component: Component
) : CancellableEvent()