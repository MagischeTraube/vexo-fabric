package xyz.vexo.utils

import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ClientTickEvent
import xyz.vexo.events.impl.ServerLeaveEvent
import xyz.vexo.events.impl.WorldJoinEvent

data class Commission(val name: String, val percent: Double) {
    val isDone: Boolean get() = percent >= 100.0
}

object CommissionUtils {
    private const val UPDATE_INTERVAL_TICKS = 10
    private const val WIDGET_HEADER = "Commissions"

    private val AREA_SYMBOLS = charArrayOf('⏣', '\uE067')

    private const val GLACITE_START_Z = 200.0

    private val commissionTabStatusRegex = Regex("""^\s+(.+): (?:([\d.]+)%|DONE)\s*$""")

    var commissions: List<Commission> = emptyList()
        private set

    var isWidgetShown = false
        private set

    var currentArea: String? = null
        private set

    private var tick = 0

    fun isInGlaciteArea(z: Double): Boolean = z > GLACITE_START_Z

    @EventHandler
    fun onTick(event: ClientTickEvent) {
        if (++tick % UPDATE_INTERVAL_TICKS != 0) return
        if (!LocationUtils.isIn(Location.DwarvenMines, Location.CrystalHollows, Location.Mineshaft)) return clear()

        val entries = TablistUtils.getSortedEntries()
        val headerIndex = entries.indexOfFirst { it.trim().startsWith(WIDGET_HEADER) }
        isWidgetShown = headerIndex >= 0
        commissions = if (isWidgetShown) parseCommissionsFromTab(entries.drop(headerIndex + 1)) else emptyList()
        currentArea = readArea()
    }

    @EventHandler
    fun onWorldJoin(event: WorldJoinEvent) = clear()

    @EventHandler
    fun onLeave(event: ServerLeaveEvent) = clear()

    private fun parseCommissionsFromTab(lines: List<String>): List<Commission> =
        lines.map { commissionTabStatusRegex.find(it) }
            .takeWhile { it != null }
            .filterNotNull()
            .map { match ->
                val percent = match.groupValues[2]
                Commission(match.groupValues[1].trim(), if (percent.isEmpty()) 100.0 else percent.toDoubleOrNull() ?: 0.0)
            }

    private fun readArea(): String? =
        ScoreboardUtils.getEntries()
            .firstOrNull { it.indexOfAny(AREA_SYMBOLS) >= 0 }
            ?.filter { it in ' '..'~' }
            ?.trim()

    private fun clear() {
        commissions = emptyList()
        isWidgetShown = false
        currentArea = null
    }
}
