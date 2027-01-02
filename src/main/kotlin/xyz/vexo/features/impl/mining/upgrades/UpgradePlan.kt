package xyz.vexo.features.impl.mining.upgrades

import xyz.vexo.features.impl.mining.MineshaftGuide
import xyz.vexo.utils.Lantern
import xyz.vexo.utils.MiningStats

/** Hours of mining after which the suggested upgrade of a place has earned the most, e.g. the tier of a gem. */
private const val PLANNED_HOURS = 100
private const val MIN_COINS_PER_HOUR = 1_000.0

/** An upgrade that is worth buying. */
class Suggestion(val upgrade: Upgrade, val price: Double, val coinsPerHour: Double) {
    val paybackHours get() = price / coinsPerHour

    /** The player has it already but does not use it. */
    val isOwned get() = price == 0.0
}

/** @param markedKey Key of the mark the user can take back, null if the scan found it. */
class ObtainedItem(val entry: CatalogEntry, val note: String, val markedKey: String?)

/** What to buy next and what is there already, worked out from the scan and the marks of the user. */
class UpgradePlan private constructor(
    private val state: UpgradeState,
    private val calculateProfit: (MiningStats, Lantern?) -> Double,
    val obtained: List<ObtainedItem>
) {
    val coinsPerHour = state.profit()
    val suggestions: List<Suggestion> = state.findUpgrades().mapNotNull(::suggest).groupBy { it.upgrade.place }.values.map(::pickBest)

    private fun UpgradeState.profit() = calculateProfit(toStats(), lantern)

    private fun Upgrade.bestUse(state: UpgradeState) = apply(state).maxBy { it.profit() }

    private fun suggest(upgrade: Upgrade): Suggestion? {
        val price = upgrade.price ?: return null
        val gain = upgrade.bestUse(state).profit() - coinsPerHour
        return if (gain < MIN_COINS_PER_HOUR) null else Suggestion(upgrade, price, gain)
    }

    private fun pickBest(options: List<Suggestion>): Suggestion {
        fun earned(option: Suggestion) = option.coinsPerHour * PLANNED_HOURS - option.price
        val best = options.maxBy(::earned)
        return if (earned(best) > 0) best else options.minBy { it.paybackHours }
    }

    /** Coins per hour after buying each of the suggestions in this order. What no longer helps by then is not used. */
    fun totalsAfter(suggestions: List<Suggestion>): List<Double> {
        var current = state
        return suggestions.map { suggestion ->
            current = listOf(current, suggestion.upgrade.bestUse(current)).maxBy { it.profit() }
            current.profit()
        }
    }

    companion object {
        fun create(scan: MiningStats, items: PlayerItems, marks: List<ObtainedUpgrade>): UpgradePlan {
            val calculateProfit = MineshaftGuide.createProfitCalculator()
            val marked = mutableListOf<ObtainedItem>()
            val waiting = marks.toMutableList()
            val start = UpgradeState.of(scan, items)
            var state = start
            do {
                val upgrades = state.findUpgrades().associateBy { it.key }
                val mark = waiting.firstOrNull { mark -> upgrades[mark.key]?.let { !it.isScanned || mark.time > scan.scannedAt } == true }
                if (mark != null) {
                    waiting.remove(mark)
                    val upgrade = upgrades.getValue(mark.key)
                    val bought = upgrade.apply(state).maxBy { calculateProfit(it.toStats(), it.lantern) }
                    // The scanned stats have the bonuses of accessories in them already
                    state = if (upgrade.isScanned) bought else bought.copy(extra = state.extra)
                    marked += ObtainedItem(upgrade.entry, upgrade.note, mark.key)
                }
            } while (mark != null)
            return UpgradePlan(state, calculateProfit, marked + start.foundItems())
        }

        /** What the scan and the API found. */
        private fun UpgradeState.foundItems(): List<ObtainedItem> =
            listOf(scannedMining, scannedSpawning).flatMap { it.pieces.values }.distinctBy { it.item.id }.flatMap { piece ->
                val recombobulator = UpgradeCatalog.entries[RECOMBOBULATOR]?.takeIf { piece.isRecombobulated }
                val upgrades = piece.mounted.values + piece.gems.values + listOfNotNull(recombobulator)
                listOf(ObtainedItem(piece.item, "", null)) + upgrades.map { ObtainedItem(it, "On ${piece.item.name}", null) }
            } + listOf(scannedMining, scannedSpawning).mapNotNull { it.pet }.distinctBy { it.name }
                .mapNotNull { pet -> pet.entry?.let { ObtainedItem(it, "Level ${pet.level}", null) } } +
                owned.values.map { ObtainedItem(it, "", null) } +
                UpgradeCatalog.entries.values.filter { it.slot == "DEPLOYABLE" && it.name == lantern?.standName }.map { ObtainedItem(it, "", null) } +
                stacks.mapNotNull { (id, count) ->
                    UpgradeCatalog.entries[id]?.takeIf { count > 0 }?.let { ObtainedItem(it, "$count of ${it.maxStack}", null) }
                }
    }
}
