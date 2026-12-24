package xyz.vexo.utils

import xyz.vexo.utils.ConsumableTracker.Consumable

class ConsumableExpiryWatcher {
    enum class Crossing { REMINDER, EXPIRED }

    private val last = HashMap<Consumable, Long>()

    /**
     * Call once per tick for every watched consumable.
     *
     * @param reminderSeconds Seconds before the end to remind at, 0 for no reminder.
     * @return What was crossed since the last check, null if nothing; nothing on the first check or while the time
     * is unknown.
     */
    fun update(consumable: Consumable, reminderSeconds: Long): Crossing? {
        val timer = ConsumableTracker.timer(consumable)
        val now = if (timer.unknown) -1L else timer.remainingSeconds
        val prev = last.put(consumable, now) ?: return null
        if (prev <= 0 || now < 0) return null
        return when {
            now == 0L -> Crossing.EXPIRED
            reminderSeconds > 0 && prev > reminderSeconds && now <= reminderSeconds -> Crossing.REMINDER
            else -> null
        }
    }

    fun reset() = last.clear()
}

/** [seconds] as "1h 5m", "5m" or "30s". */
fun formatDuration(seconds: Long): String {
    val h = seconds / 3600
    val m = seconds % 3600 / 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        m > 0 -> "${m}m"
        else -> "${seconds}s"
    }
}
