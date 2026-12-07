package xyz.vexo.utils

import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import xyz.vexo.events.impl.SackChange
import xyz.vexo.events.impl.SackUpdateEvent

object SackUtils {

    /** " +80 Rough Jade Gemstone (Gemstone Sack)" */
    private val changeRegex = Regex(""" *([+-][\d,]+) (.+) \((.+)\)""")

    /**
     * Parses a "[Sacks] +x items" system chat message into a [SackUpdateEvent].
     * Returns null if the message is not a sack message.
     *
     * @param message The system chat message to parse.
     * @return The parsed [SackUpdateEvent] or null if the message is not a sack message.
     */
    fun parse(message: Component): SackUpdateEvent? {
        if (!message.string.trim().startsWith("[Sacks]")) return null

        val hovers = hoverTexts(message).toList()
        val added = hovers.firstOrNull { it.trim().startsWith("Added") }.orEmpty()
        val removed = hovers.firstOrNull { it.trim().startsWith("Removed") }.orEmpty()
        if (added.isEmpty() && removed.isEmpty()) return null

        val changes = changeRegex.findAll("$added\n$removed").map { match ->
            SackChange(
                delta = match.groupValues[1].replace(",", "").toInt(),
                itemName = match.groupValues[2],
                sacks = match.groupValues[3].split(", ")
            )
        }.toList()

        return SackUpdateEvent(
            changes,
            otherItemsAdded = "other items" in added,
            otherItemsRemoved = "other items" in removed
        )
    }

    /**
     * Extracts all hover text from a component and its siblings.
     *
     * @param component The component to extract hover text from.
     * @return A sequence of strings containing all hover text.
     */
    private fun hoverTexts(component: Component): Sequence<String> = sequence {
        (component.style.hoverEvent as? HoverEvent.ShowText)?.let { yield(it.value.string) }
        for (sibling in component.siblings) yieldAll(hoverTexts(sibling))
    }
}