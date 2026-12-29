package xyz.vexo.utils

import java.util.Locale
import kotlin.math.abs

/**
 * Formats a number with a fixed amount of decimal places. Always uses "." as decimal separator.
 *
 * @param value The number.
 * @param decimals The decimal places.
 * @param grouping Whether thousands are separated by ",", e.g. "12,345.0".
 * @param trimZeros Whether trailing zeros are removed, e.g. "5" instead of "5.0".
 */
fun formatNumber(value: Number, decimals: Int = 1, grouping: Boolean = false, trimZeros: Boolean = false): String {
    val pattern = if (grouping) "%,.${decimals}f" else "%.${decimals}f"
    val text = pattern.format(Locale.US, value.toDouble())
    return if (trimZeros && '.' in text) text.trimEnd('0').removeSuffix(".") else text
}

/**
 * Formats a number short with B, M or k, e.g. "1.3M", "-310.0k". Values below 1,000 have no decimal places.
 *
 * @param value The number.
 * @param decimals The decimal places for thousands.
 * @param largeDecimals The decimal places for millions and billions.
 */
fun formatCompact(value: Number, decimals: Int = 1, largeDecimals: Int = decimals): String {
    val number = value.toDouble()
    val a = abs(number)
    return when {
        a >= 1e9 -> formatNumber(number / 1e9, largeDecimals) + "B"
        a >= 1e6 -> formatNumber(number / 1e6, largeDecimals) + "M"
        a >= 1e3 -> formatNumber(number / 1e3, decimals) + "k"
        else -> formatNumber(number, 0)
    }
}

/**
 * Formats a coin amount short, e.g. "1.25M", "-310.0k".
 *
 * @param value The coins.
 * @param decimals The decimal places for thousands.
 * @param largeDecimals The decimal places for millions and billions.
 */
fun formatCoins(value: Double, decimals: Int = 1, largeDecimals: Int = 2): String =
    formatCompact(value, decimals, largeDecimals)

/**
 * Formats a duration in milliseconds as e.g. "1h 2m 3.4s".
 *
 * @param time The duration in milliseconds.
 * @param decimals The decimal places of the seconds.
 */
fun formatTime(time: Long, decimals: Int = 1): String {
    if (time == 0L) return "0s"
    var remaining = time
    val hours = (remaining / 3600000).toInt().let {
        remaining -= it * 3600000L
        if (it > 0) "${it}h " else ""
    }
    val minutes = (remaining / 60000).toInt().let {
        remaining -= it * 60000L
        if (it > 0) "${it}m " else ""
    }
    return "$hours$minutes${formatNumber(remaining / 1000f, decimals)}s"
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

/**
 * [seconds] as "1:05:09", without the hours as "5:09".
 *
 * @param seconds The duration in seconds.
 * @param showHours Whether full hours are split off, otherwise the minutes keep counting, e.g. "65:09".
 */
fun formatClock(seconds: Long, showHours: Boolean = true): String {
    val h = if (showHours) seconds / 3600 else 0
    val m = (seconds - h * 3600) / 60
    val sec = (seconds % 60).toString().padStart(2, '0')
    return if (h > 0) "$h:${m.toString().padStart(2, '0')}:$sec" else "$m:$sec"
}

/** [millis] as "5m09s". */
fun formatMinutesSeconds(millis: Int): String {
    val totalSeconds = millis / 1000
    return "${totalSeconds / 60}m${(totalSeconds % 60).toString().padStart(2, '0')}s"
}
