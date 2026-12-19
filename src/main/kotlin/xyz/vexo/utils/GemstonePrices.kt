package xyz.vexo.utils

/** Gemstone tiers that can be sold, with how many Rough gems one is worth. */
enum class GemTier(val displayName: String, val roughValue: Double) {
    ROUGH("Rough", 1.0),
    FLAWED("Flawed", 80.0),
    FINE("Fine", 6_400.0),
    FLAWLESS("Flawless", 512_000.0);

    fun itemId(gem: ShaftGem): String = "${name}_${gem.name}_GEM"
}

/**
 * How to sell a gem for the most coins.
 *
 * @param tier The tier to sell on the Bazaar, or null when selling to an NPC (every tier pays the same there).
 * @param coinsPerRough Coins one Rough gem is worth when sold this way.
 */
data class BestSell(val gem: ShaftGem, val tier: GemTier?, val coinsPerRough: Double) {
    val npc: Boolean get() = tier == null
    val coinsPerFine: Double get() = coinsPerRough * GemTier.FINE.roughValue
}

object GemstonePrices {
    /** Rough and Flawed Bazaar prices are thin and easy to manipulate, so gems are only priced by these tiers. */
    private val BAZAAR_TIERS = listOf(GemTier.FINE, GemTier.FLAWLESS)

    /**
     * Bazaar price after tax, 0 if unknown or [PriceOptions.npc].
     *
     * @param id Item id to get the price for.
     * @param options Price options.
     * @return Bazaar price after tax, 0 if unknown or [PriceOptions.npc].
     */
    fun bazaarSell(id: String, options: PriceOptions): Double {
        if (options.npc) return 0.0
        return PriceUtils.getPrice(id, options).coerceAtLeast(0).toDouble()
    }

    /**
     * NPC sell price, 0 if unknown.
     *
     * @param id Item id to get the price for.
     * @return NPC sell price, 0 if unknown.
     */
    fun npcSell(id: String): Double = PriceUtils.getPrice(id, PriceOptions(npc = true)).coerceAtLeast(0).toDouble()

    /**
     * Sell price of a loot item by id, gemstones go through [gemPrice] to skip implausible tiers.
     *
     * @param id Item id to get the price for.
     * @param options Price options.
     * @return Sell price of the item.
     */
    fun lootPrice(id: String, options: PriceOptions): Double {
        for (gem in ShaftGem.entries) {
            val tier = GemTier.entries.firstOrNull { it.itemId(gem) == id } ?: continue
            return gemPrice(gem, tier, options)
        }
        return sellPrice(id, options)
    }

    /**
     * Bazaar price, or the NPC price if that pays more.
     *
     * @param id Item id to get the price for.
     * @param options Price options.
     * @return Bazaar price, or the NPC price if that pays more.
     */
    fun sellPrice(id: String, options: PriceOptions): Double = maxOf(bazaarSell(id, options), npcSell(id))

    /**
     * The NPC pays the same per Rough for every tier, the highest one counts in case some are missing.
     *
     * @param gem Gem to get the price for.
     * @return NPC price per Rough.
     */
    private fun npcPerRough(gem: ShaftGem): Double = GemTier.entries.maxOf { npcSell(it.itemId(gem)) / it.roughValue }

    /**
     * Best way to sell [gem]: Fine or Flawless on the Bazaar, or the NPC if it pays more.
     *
     * @param gem Gem to get the best sell for.
     * @param options Price options.
     * @return Best sell for the gem.
     */
    fun bestSell(gem: ShaftGem, options: PriceOptions): BestSell {
        val bazaar = BAZAAR_TIERS
            .map { tier -> BestSell(gem, tier, bazaarSell(tier.itemId(gem), options) / tier.roughValue) }
            .maxBy { it.coinsPerRough }
        val npc = npcPerRough(gem)
        return if (bazaar.coinsPerRough > npc) bazaar else BestSell(gem, null, npc)
    }

    /**
     * Coins one gem of [tier] is worth when compacted and sold the best way (see [bestSell]).
     *
     * @param gem Gem to get the price for.
     * @param tier Tier of the gem.
     * @param options Price options.
     * @return Coins one gem of [tier] is worth when compacted and sold the best way.
     */
    fun gemPrice(gem: ShaftGem, tier: GemTier, options: PriceOptions): Double =
        bestSell(gem, options).coinsPerRough * tier.roughValue
}
