package xyz.vexo.utils

import com.google.gson.JsonObject
import java.io.File
import xyz.vexo.Vexo

object MiningUtils : Loadable {
    private val statsFile = File(Vexo.configDir, "miningstats.json")

    /** Result of the last `/vexo miningstats` scan, or null if there is none for this account (or only one without loadouts). */
    @Volatile var miningStats: MiningStats? = null
        private set

    fun saveStats(stats: MiningStats) {
        miningStats = stats
        runCatching { statsFile.writeText(Vexo.gson.toJson(stats)) }.onFailure { logError(it, this) }
    }

    override fun load() {
        if (!statsFile.exists()) return
        runCatching { parseStats(statsFile.readText()) }
            .onSuccess { loaded ->
                miningStats = loaded?.takeIf {
                    it.playerId == Vexo.mc.user.profileId.toString() && it.spawning != null && it.mining != null
                }
            }
            .onFailure { logError(it, this) }
    }

    /**
     * Reads a saved scan.
     *
     * @param json The JSON string to parse.
     * @return The parsed mining stats, or null if the JSON is invalid.
     */
    private fun parseStats(json: String): MiningStats? {
        val root = Vexo.gson.fromJson(json, JsonObject::class.java) ?: return null
        val known = MiningStat.entries.map { it.name }.toSet()
        for (loadout in listOf("spawning", "mining")) {
            val stats = (root[loadout] as? JsonObject)?.get("stats") as? JsonObject ?: continue
            (stats.keySet() - known).forEach { stats.remove(it) }
        }
        return Vexo.gson.fromJson(root, MiningStats::class.java)
    }

    private val drillFuelRegex = Regex("""([\d,.]+k?)/([\d,.]+k?) Drill Fuel""")

    /**
     * Reads the drill fuel from an action bar text.
     *
     * @return The fuel and its maximum, or null if the text has no drill fuel.
     */
    fun parseDrillFuel(text: String): Pair<Int, Int>? {
        val match = drillFuelRegex.find(text) ?: return null
        val current = parseAmount(match.groupValues[1]) ?: return null
        val max = parseAmount(match.groupValues[2]) ?: return null
        return if (max > 0) current to max else null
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
}
