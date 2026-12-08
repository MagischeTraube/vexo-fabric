package xyz.vexo.utils

import kotlin.math.roundToInt
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ChatMessagePacketEvent
import xyz.vexo.events.impl.ServerLeaveEvent
import xyz.vexo.events.impl.WorldJoinEvent

object MiningUtils {
    private val drillFuelRegex = Regex("""([\d,.]+k?)/([\d,.]+k?) Drill Fuel""")

    @Volatile var drillFuel: Int = 0
        private set

    @Volatile var drillFuelMax: Int = 0
        private set

    val hasDrillFuel: Boolean get() = drillFuelMax > 0

    /** Remaining fuel in percent (0.0 - 100.0). */
    val drillFuelPercent: Double
        get() = if (drillFuelMax > 0) drillFuel * 100.0 / drillFuelMax else 0.0

    fun drillFuelText(): String = "${formatNumber(drillFuel)}/${formatCompact(drillFuelMax)} Drill Fuel"

    fun drillFuelTextWithPercent(): String =
        "${drillFuelText()} (${(drillFuelPercent * 10).roundToInt() / 10.0}%)"

    fun reset() {
        drillFuel = 0
        drillFuelMax = 0
    }

    @EventHandler
    fun onWorldJoin(event: WorldJoinEvent) = reset()

    @EventHandler
    fun onLeave(event: ServerLeaveEvent) = reset()

    @EventHandler
    fun onChat(event: ChatMessagePacketEvent) {
        val match = drillFuelRegex.find(event.unformattedMessage) ?: return

        val current = parseAmount(match.groupValues[1]) ?: return
        val max = parseAmount(match.groupValues[2]) ?: return
        if (max <= 0) return

        drillFuel = current
        drillFuelMax = max
    }

    /**
     * Parses a drill fuel amount like "932", "3,000", "3k", or "1.5k" into an integer.
     *
     * @param raw The raw string to parse.
     * @return The parsed integer, or null if the string is invalid.
     */
    private fun parseAmount(raw: String): Int? {
        val isThousands = raw.endsWith("k")
        val number = if (isThousands) raw.dropLast(1) else raw

        val value = number.replace(",", "").toDoubleOrNull() ?: return null
        return (if (isThousands) value * 1_000 else value).toInt()
    }

    /**
     * Formats a number into a compact string like "932", "3k", or "1.5k".
     *
     * @param value The number to format.
     * @return The formatted string.
     */
    private fun formatCompact(value: Int): String =
        if (value >= 1_000) "${(value / 100.0).roundToInt() / 10.0}".removeSuffix(".0") + "k"
        else value.toString()

    /**
     * Formats a number with commas as thousands separators.
     *
     * @param value The number to format.
     * @return The formatted string.
     */
    private fun formatNumber(value: Int): String =
        value.toString().reversed().chunked(3).joinToString(",").reversed()
}