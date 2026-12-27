package xyz.vexo.features.impl.misc.reminders

private val durationPart = Regex("""(\d+)\s*([dhms])""")
private val strictDuration = Regex("""(?:\d{1,6}[dhms])+""")

/** Reads durations the server writes, e.g. "27h 36m" or "1 hour 5 minutes". */
fun readDurationSeconds(text: String): Long? =
    durationPart.findAll(text.lowercase())
        .map { it.groupValues[1].toLong() * secondsPerUnit(it.groupValues[2]) }
        .toList().takeIf { it.isNotEmpty() }?.sum()

/** Reads durations the user types, e.g. "45m" or "1h30m". */
fun parseDurationSeconds(input: String): Long? =
    input.lowercase().takeIf(strictDuration::matches)?.let(::readDurationSeconds)

private fun secondsPerUnit(unit: String): Long = when (unit) {
    "d" -> 86_400
    "h" -> 3_600
    "m" -> 60
    else -> 1
}
