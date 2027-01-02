package xyz.vexo.utils

/** Stats the Mineshaft model needs, named exactly like in the SkyBlock menus. */
enum class MiningStat(val displayName: String) {
    MINING_SPEED("Mining Speed"),
    GEMSTONE_SPREAD("Gemstone Spread"),
    PRISTINE("Pristine"),
    MINING_FORTUNE("Mining Fortune"),
    GEMSTONE_FORTUNE("Gemstone Fortune"),
    COLD_RESISTANCE("Cold Resistance");

    companion object {
        private val lineRegex = Regex(
            "^[^A-Za-z0-9+-]*(" + entries.joinToString("|") { it.displayName } + """):?\s+[^\w+\s-]*([\d,]+(?:\.\d+)?)%?(?:\s.*)?$"""
        )

        /**
         * Parses a stat line from a menu.
         *
         * @param line The line without formatting codes.
         * @return The stat and its value, or null if the line is not a mining stat.
         */
        fun parseLine(line: String): Pair<MiningStat, Double>? {
            val match = lineRegex.matchEntire(line) ?: return null
            val stat = entries.first { it.displayName == match.groupValues[1] }
            val value = match.groupValues[2].replace(",", "").toDoubleOrNull() ?: return null
            return stat to value
        }
    }
}

/**
 * A Heart of the Mountain perk or ability.
 *
 * @param level The level without the Blue Cheese bonus. Locked perks are 0. Perks and abilities
 * that show no level in the menu are 1 once unlocked.
 * @param bonusLevel Extra level from the Blue Cheese Goblin Omelette (0 or 1).
 * @param maxLevel The max level, or null if the menu does not show it.
 * @param enabled Whether the perk is enabled, or the ability is selected.
 */
data class HotmPerk(
    val name: String = "",
    val level: Int = 0,
    val bonusLevel: Int = 0,
    val maxLevel: Int? = null,
    val enabled: Boolean = false
) {
    val isUnlocked: Boolean get() = level > 0
}

/**
 * Everything read with one SkyBlock loadout equipped. Skipped parts are empty / null.
 *
 * @param perks All perks of the loadout's HOTM tree by name, including locked ones.
 * @param stats All stats the menus listed. Stats with a value of 0 can be hidden by the menu.
 * @param location Where the stats were read; some stats differ between islands.
 * @param pet Pet equipped while the stats were read (its stats are in [stats]), null if none was seen.
 * @param petLevel Level of [pet].
 * @param drill Name of the drill that was held.
 * @param drillEnchants Mining enchants of the drill by name, e.g. "Flowstate" to 3.
 * @param fuelTank Fuel tank of the drill without " Fuel Tank", e.g. "Perfectly-Cut", or null if none was found.
 * @param pendantOfDivan Whether a Pendant of Divan was equipped (+2.5 Gemstone Spread in Mineshafts).
 * @param gemFortuneEquipment Gemstones whose equipment piece was equipped (see [MiningStats.GEM_EQUIPMENT]).
 * @param gear The drill, armor and equipment. Older saves don't have it.
 */
data class MiningLoadout(
    val perks: Map<String, HotmPerk> = emptyMap(),
    val stats: Map<MiningStat, Double> = emptyMap(),
    val location: Location = Location.Unknown,
    val pet: String? = null,
    val petLevel: Int = 0,
    val drill: String? = null,
    val drillEnchants: Map<String, Int> = emptyMap(),
    val fuelTank: String? = null,
    val pendantOfDivan: Boolean = false,
    val gemFortuneEquipment: Set<ShaftGem> = emptySet(),
    val gear: List<GearItem> = emptyList()
) {
    /** Level of the Glacite Golem, 0 if another pet or none is equipped. */
    val golemLevel: Int get() = if (pet == MiningStats.GLACITE_GOLEM) petLevel else 0

    /** Ruby, Gemstone, Topaz or Jasper Drill: +800 Mining Speed on gemstones. */
    val isGemstoneDrill: Boolean get() = drill?.let(GEMSTONE_DRILL_REGEX::containsMatchIn) == true

    /** Whether the drill has the Glacial reforge (+fortune per Cold). */
    val isGlacial: Boolean get() = drill?.contains("Glacial") == true

    /**
     * Value of [stat], 0 if it was not listed.
     *
     * @param stat The stat to get the value of.
     * @return The value of the stat, or 0 if it was not listed.
     */
    fun stat(stat: MiningStat): Double = stats[stat] ?: 0.0

    /**
     * @param name The enchant's name, e.g. "Flowstate".
     * @return The level of the enchant, or 0 if it was not listed.
     */
    fun enchant(name: String): Int = drillEnchants[name] ?: 0

    /**
     * @param name The perk's menu name, e.g. "Mining Speed".
     * @param withOmelette Whether the Blue Cheese Goblin Omelette's extra level counts.
     * @return The effective level, 0 if the perk is locked or disabled.
     */
    fun perk(name: String, withOmelette: Boolean = true): Int {
        val perk = perks[name]?.takeIf { it.isUnlocked && it.enabled } ?: return 0
        return perk.level + if (withOmelette) perk.bonusLevel else 0
    }

    /** Takes the parts that were skipped here from [other], the gear belongs to the stats. */
    fun filledFrom(other: MiningLoadout): MiningLoadout {
        val gear = if (stats.isEmpty()) other else this
        return gear.copy(perks = perks.ifEmpty { other.perks })
    }

    private companion object {
        val GEMSTONE_DRILL_REGEX = Regex("""\b(?:Ruby|Gemstone|Topaz|Jasper) Drill\b""")
    }
}

/**
 * Result of a `/vexo miningstats` scan.
 *
 * @param playerId UUID of the account the scan belongs to.
 * @param scannedAt When the scan finished (epoch millis).
 * @param spawning The loadout used in the tunnels to spawn Mineshafts. Its tree also decides what a shaft spawns
 * with (corpses, crystal, Vanguard).
 * @param mining The loadout used inside Mineshafts.
 * @param shards Levels of the mining attributes from `/am` by shard name (see [MINING_SHARDS]), null if skipped.
 * @param corpseMilestone Highest Frozen Corpse milestone reached (0-7) from `/corpsemilestones`, null if skipped.
 *
 * The loadouts are nullable because older saves don't have them; those have to be scanned again.
 */
data class MiningStats(
    val playerId: String = "",
    val scannedAt: Long = 0L,
    val spawning: MiningLoadout? = null,
    val mining: MiningLoadout? = null,
    val shards: Map<String, Int>? = null,
    val corpseMilestone: Int? = null
) {
    /** Attribute level of a shard from [MINING_SHARDS], 0 if not owned or skipped. */
    fun shard(name: String): Int = shards?.get(name) ?: 0

    companion object {
        val MINING_ENCHANTS = listOf("Flowstate", "Lapidary", "Paleontologist")

        const val GLACITE_GOLEM = "Glacite Golem"

        /** Equipment that gives +30 Mining Fortune on one gemstone. */
        val GEM_EQUIPMENT = mapOf(
            "Amber Necklace" to ShaftGem.AMBER,
            "Sapphire Cloak" to ShaftGem.SAPPHIRE,
            "Jade Belt" to ShaftGem.JADE,
            "Amethyst Gauntlet" to ShaftGem.AMETHYST
        )

        val MINING_SHARDS = mapOf(
            "Abyssal Miner" to "Pickaxe Cooldown",
            "Scrappy" to "Scrap Chance",
            "Bal" to "Deep Technique",
            "Littlefoot" to "Freezing Spread",
            "Packrat" to "Fiesta Fortune",
            "Scatha" to "Glossy Fortune",
            "Gemzie" to "Devouring Spread",
            "Flitter" to "Fortunate Miner",
            "Miner Zombie" to "Rotten Pickaxe",
            "Galaxy Fish" to "Ultimate DNA"
        )
    }
}
