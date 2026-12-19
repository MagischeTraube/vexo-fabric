package xyz.vexo.utils

import java.awt.Color
import java.util.Locale
import kotlin.math.abs

/**
 * Returns the color associated with the given rarity.
 *
 * @param rarity The rarity to get the color for.
 * @return The color associated with the given rarity.
 */
fun rarityColor(rarity: String?): Color {
    return when (rarity?.uppercase()) {
        "COMMON" -> Color(0xFFFFFF)
        "UNCOMMON" -> Color(0x55FF55)
        "RARE" -> Color(0x5555FF)
        "EPIC" -> Color(0xAA00AA)
        "LEGENDARY" -> Color(0xFFAA00)
        "MYTHIC" -> Color(0xFF55FF)
        "SPECIAL", "VERY SPECIAL" -> Color(0xFF5555)
        "DIVINE" -> Color(0x55FFFF)
        "ULTIMATE" -> Color(0xAA0000)
        else -> Color(0xAAAAAA)
    }
}

/**
 * Formats a coin amount short, e.g. "1.25M", "-310.0k".
 *
 * @param value The coins.
 * @return The short text, with B, M or k for billions, millions and thousands, and a minus sign for negative amounts.
 */
fun formatCoins(value: Double): String {
    val a = abs(value)
    val sign = if (value < 0) "-" else ""
    return sign + when {
        a >= 1e9 -> "%.2fB".format(Locale.US, a / 1e9)
        a >= 1e6 -> "%.2fM".format(Locale.US, a / 1e6)
        a >= 1e3 -> "%.1fk".format(Locale.US, a / 1e3)
        else -> "%.0f".format(Locale.US, a)
    }
}