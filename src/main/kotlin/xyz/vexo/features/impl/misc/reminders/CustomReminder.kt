package xyz.vexo.features.impl.misc.reminders

import xyz.vexo.features.impl.chat.filter.MessagePattern
import xyz.vexo.utils.formatDuration
import java.time.LocalTime
import java.time.ZonedDateTime

class CustomReminder(
    val type: Type = Type.ONCE,
    val text: String = "",
    val seconds: Long = 0,
    val dailyTime: String = "",
    val trigger: String = "",
    var dueAt: Long? = null
) {
    enum class Type { ONCE, REPEATING, DAILY, CHAT }

    @delegate:Transient
    private val pattern by lazy { MessagePattern(trigger) }

    fun startIfTriggered(message: String): Boolean {
        if (type != Type.CHAT || !pattern.matches(message)) return false
        dueAt = System.currentTimeMillis() + seconds * 1000
        return true
    }

    fun scheduleNext(now: Long = System.currentTimeMillis()) {
        dueAt = when (type) {
            Type.REPEATING -> now + seconds * 1000
            Type.DAILY -> nextDailyTime()
            Type.ONCE, Type.CHAT -> null
        }
    }

    private fun nextDailyTime(): Long {
        val now = ZonedDateTime.now()
        val today = now.with(LocalTime.parse(dailyTime))
        return (if (today.isAfter(now)) today else today.plusDays(1)).toInstant().toEpochMilli()
    }

    fun describe(): String = when (type) {
        Type.ONCE -> "once"
        Type.REPEATING -> "every ${formatDuration(seconds)}"
        Type.DAILY -> "daily at $dailyTime"
        Type.CHAT -> "${formatDuration(seconds)} after \"$trigger\""
    }
}
