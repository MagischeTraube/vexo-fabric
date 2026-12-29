package xyz.vexo.utils

import net.minecraft.client.multiplayer.PlayerInfo
import xyz.vexo.Vexo.mc

object TablistUtils {
    /**
     * Returns a list of entries from the tablist.
     *
     * @return A list of entries from the tablist.
     */
    fun getEntries(): List<String> =
        mc.connection?.getListedOnlinePlayers()
            ?.map(::entryText)
            ?: emptyList()

    /**
     * Returns the entries in the order the tablist shows them, so widget lines follow their header.
     *
     * @return The sorted entries.
     */
    fun getSortedEntries(): List<String> =
        mc.connection?.getListedOnlinePlayers()
            ?.sortedWith(displayOrder)
            ?.map(::entryText)
            ?: emptyList()

    private val displayOrder: Comparator<PlayerInfo> =
        compareByDescending<PlayerInfo> { it.tabListOrder }
            .thenBy { it.team?.name.orEmpty() }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.profile.name }

    private fun entryText(info: PlayerInfo): String =
        info.tabListDisplayName?.string?.removeFormatting() ?: info.profile.name

    /**
     * Returns the first entry that matches the given regex.
     *
     * @param pattern The regex pattern to match.
     * @return The first entry that matches the pattern, or null if no match is found.
     */
    fun find(pattern: Regex): String? =
        getEntries().firstOrNull { pattern.containsMatchIn(it) }

    /**
     * Returns a list of entries that match the given regex.
     *
     * @param pattern The regex pattern to match.
     * @return A list of entries that match the pattern.
     */
    fun findAll(pattern: Regex): List<String> =
        getEntries().filter { pattern.containsMatchIn(it) }
}
