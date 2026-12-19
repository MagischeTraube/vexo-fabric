package xyz.vexo.utils

/**
 * One row of a Frozen Corpse loot table: [amount] of [id] with [weight] out of the table's total weight per roll.
 * A null [id] is loot that is counted as worth nothing.
 */
class LootEntry(val id: String?, val amount: Int, val weight: Int)

/**
 * Loot of a Frozen Corpse type.
 *
 * @param keyId Item id of the key that opening it uses up, or null if it needs none.
 * @param averageRolls Average loot rolls before extra-roll bonuses.
 */
class CorpseLootTable(val keyId: String?, val averageRolls: Double, val entries: List<LootEntry>) {
    private val totalWeight = entries.sumOf { it.weight }.toDouble()

    /** Expected coins of one roll, with [price] giving the coins of one item by its id. */
    fun coinsPerRoll(price: (String) -> Double): Double =
        entries.sumOf { entry -> entry.id?.let { entry.weight * entry.amount * price(it) } ?: 0.0 } / totalWeight
}

/**
 * Frozen Corpse loot tables.
 */
object CorpseLoot {
    private const val EXTRA_ROLL_PER_GIFTS_LEVEL = 0.002
    private const val EXTRA_ROLL_PER_MILESTONE = 0.10

    private val MINESHAFT_GEMS = listOf("AQUAMARINE", "CITRINE", "ONYX", "PERIDOT")

    private fun item(id: String, amount: Int, weight: Int) = listOf(LootEntry(id, amount, weight))
    private fun gems(tier: String, amount: Int, weight: Int) = MINESHAFT_GEMS.map { LootEntry("${tier}_${it}_GEM", amount, weight) }
    /* OPAL is missing */
    private fun crystals(weight: Int) = List(MINESHAFT_GEMS.size + 1) { LootEntry(null, 1, weight) }
    private fun eggs(amount: Int, coloredWeight: Int, plainWeight: Int) =
        listOf("GREEN", "RED", "YELLOW").map { LootEntry("GOBLIN_EGG_$it", amount, coloredWeight) } +
            LootEntry("GOBLIN_EGG", amount, plainWeight)
    private fun enchanted(amount: Int, weight: Int) =
        listOf("GLACITE", "TUNGSTEN", "UMBER").map { LootEntry("ENCHANTED_$it", amount, weight) }

    private val LAPIS = CorpseLootTable(
        keyId = null, averageRolls = 4.5, entries = listOf(
            item("BEJEWELED_HANDLE", 4, 25), item("GLACITE_AMALGAMATION", 1, 25), item("REFINED_TUNGSTEN", 1, 25),
            item("REFINED_UMBER", 1, 25), item("TUNGSTEN_KEY", 1, 25), item("UMBER_KEY", 1, 25),
            item("BEJEWELED_HANDLE", 2, 50), item("BEJEWELED_HANDLE", 1, 100),
            enchanted(4, 125), gems("FINE", 2, 125), eggs(4, 175, 200),
            enchanted(2, 250), gems("FINE", 1, 250), item("GLACITE_JEWEL", 2, 250), eggs(2, 350, 400),
            enchanted(1, 500), gems("FLAWED", 40, 500), item("GLACITE_JEWEL", 1, 500), item("SUSPICIOUS_SCRAP", 1, 500),
            eggs(1, 700, 800), gems("FLAWED", 20, 1000)
        ).flatten()
    )

    /** Tungsten and Umber share their table. */
    private val METAL_LOOT = listOf(
        item("CAGED_WISP", 1, 2), item("FROZEN_SCUTE", 1, 4), item("SKELETON_KEY", 1, 4),
        item("TUNGSTEN_PLATE", 1, 5), item("UMBER_PLATE", 1, 5), item("MITHRIL_PLATE", 1, 10),
        item("TUNGSTEN_KEY", 1, 10), item("UMBER_KEY", 1, 10), item("DWARVEN_OS_METALLIC_MINIS", 1, 20),
        item("GLACITE_AMALGAMATION", 1, 20), item("REFINED_TUNGSTEN", 1, 20), item("REFINED_UMBER", 1, 20),
        gems("FLAWLESS", 1, 25), crystals(40), item("GOBLIN_EGG_BLUE", 1, 80), item("ENCHANTMENT_ICE_COLD_I", 1, 80),
        item("DEAD_MANS_CHESTPLATE", 1, 100), gems("FINE", 16, 175), gems("FINE", 8, 350),
        item("SUSPICIOUS_SCRAP", 4, 350), gems("FINE", 4, 700), item("SUSPICIOUS_SCRAP", 2, 700)
    ).flatten()

    private val TUNGSTEN = CorpseLootTable("TUNGSTEN_KEY", 5.5, METAL_LOOT)
    private val UMBER = CorpseLootTable("UMBER_KEY", 5.5, METAL_LOOT)

    /** Dead Man's Chestplate is missing: it has no known weight. */
    private val VANGUARD = CorpseLootTable(
        keyId = "SKELETON_KEY", averageRolls = 6.5, entries = listOf(
            item("SHATTERED_PENDANT", 1, 5), item("CAGED_WISP", 1, 10), item("FROZEN_SCUTE", 1, 10),
            item("SKELETON_KEY", 1, 10), item("TUNGSTEN_KEY", 4, 20), item("UMBER_KEY", 4, 20),
            item("TUNGSTEN_PLATE", 1, 30), item("UMBER_PLATE", 1, 30), item("GLACITE_AMALGAMATION", 4, 40),
            item("TUNGSTEN_KEY", 2, 40), item("UMBER_KEY", 2, 40), item("MITHRIL_PLATE", 1, 60),
            item("GOBLIN_EGG_BLUE", 2, 80), gems("FLAWLESS", 2, 80), item("GLACITE_AMALGAMATION", 2, 80),
            item("REFINED_TUNGSTEN", 2, 80), item("REFINED_UMBER", 2, 80), item("SUSPICIOUS_SCRAP", 16, 80),
            item("TUNGSTEN_KEY", 1, 80), item("UMBER_KEY", 1, 80),
            crystals(120), item("DWARVEN_OS_METALLIC_MINIS", 1, 120),
            item("GOBLIN_EGG_BLUE", 1, 160), item("ENCHANTMENT_ICE_COLD_I", 1, 160), gems("FLAWLESS", 1, 160),
            item("GLACITE_AMALGAMATION", 1, 160), item("REFINED_TUNGSTEN", 1, 160), item("REFINED_UMBER", 1, 160),
            item("SUSPICIOUS_SCRAP", 8, 160)
        ).flatten()
    )

    fun table(type: CorpseType): CorpseLootTable = when (type) {
        CorpseType.LAPIS -> LAPIS
        CorpseType.TUNGSTEN -> TUNGSTEN
        CorpseType.UMBER -> UMBER
        CorpseType.VANGUARD -> VANGUARD
    }

    /**
     * Chance for one extra roll per corpse: Gifts from the Departed (0.2% per level) and
     * +10% for each of the corpse milestones III and VI.
     *
     * @param giftsFromTheDeparted Level of the Gifts from the Departed perk.
     * @param corpseMilestone Current corpse milestone level.
     * @return Probability of receiving one additional loot roll, capped at 100%.
     */
    fun extraRollChance(giftsFromTheDeparted: Int, corpseMilestone: Int): Double {
        val milestones = listOf(3, 6).count { corpseMilestone >= it }
        return (giftsFromTheDeparted * EXTRA_ROLL_PER_GIFTS_LEVEL + milestones * EXTRA_ROLL_PER_MILESTONE).coerceAtMost(1.0)
    }

    /**
     * Expected coins of opening one corpse of [type]: its loot minus the key it uses up.
     *
     * @param price Coins one item sells for, by id.
     * @param keyPrice Coins one key costs, by id.
     */
    fun profit(type: CorpseType, extraRollChance: Double, price: (String) -> Double, keyPrice: (String) -> Double): Double {
        val table = table(type)
        val loot = (table.averageRolls + extraRollChance) * table.coinsPerRoll(price)
        return loot - (table.keyId?.let(keyPrice) ?: 0.0)
    }
}
