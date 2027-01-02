package xyz.vexo.features.impl.mining.upgrades

import xyz.vexo.features.impl.mining.MineshaftGuide
import xyz.vexo.utils.Lantern
import xyz.vexo.utils.MiningStat
import xyz.vexo.utils.MiningStats

/**
 * The scan plus everything bought since then.
 *
 * @param items What the player has according to the API, worn or not.
 * @param owned Accessories and pet item by their slot. The scan can't see them.
 * @param stacks How many of a stackable buff were used.
 * @param extra Stats of upgrades that are not gear, added on top of the scan.
 */
data class UpgradeState(
    val scan: MiningStats,
    val scannedSpawning: Gear,
    val scannedMining: Gear,
    val items: PlayerItems = PlayerItems(),
    val spawning: Gear = scannedSpawning,
    val mining: Gear = scannedMining,
    val shards: Map<String, Int> = scan.shards.orEmpty(),
    val lantern: Lantern? = null,
    val owned: Map<String, CatalogEntry> = emptyMap(),
    val stacks: Map<String, Int> = emptyMap(),
    val extra: Map<MiningStat, Double> = emptyMap()
) {
    val loadouts get() = listOf(mining, spawning)

    fun toStats(): MiningStats = scan.copy(
        spawning = scan.spawning?.withGear(scannedSpawning, spawning, extra, isMining = false),
        mining = scan.mining?.withGear(scannedMining, mining, extra, isMining = true),
        shards = shards
    )

    /** @param times -1 takes the bonuses away. */
    fun plus(bonuses: List<StatBonus>, times: Int = 1): UpgradeState {
        val counted = bonuses.filter { it.condition == null && (it.per == null || it.per == "SHARD_LEVEL") }
        return copy(extra = MiningStat.entries.associateWith { stat ->
            (extra[stat] ?: 0.0) + times * counted.filter { it.stat == stat.name }.sumOf { it.value }
        })
    }

    fun changeItem(itemId: String, change: (Piece) -> Piece): UpgradeState {
        fun Gear.changed() = copy(pieces = pieces.mapValues { (_, piece) -> if (piece.item.id == itemId) change(piece) else piece })
        return copy(spawning = spawning.changed(), mining = mining.changed())
    }

    companion object {
        fun of(scan: MiningStats, items: PlayerItems = PlayerItems()): UpgradeState {
            val mining = Gear.of(scan.mining ?: scan.spawning!!)
            return UpgradeState(
                scan = scan,
                scannedSpawning = Gear.of(scan.spawning ?: scan.mining!!),
                scannedMining = mining,
                items = items,
                lantern = items.usableLantern(),
                shards = items.shardLevels() + scan.shards.orEmpty(),
                owned = items.activeAccessories(mining.pet),
                stacks = items.consumed.orEmpty()
            )
        }

        /** The best lantern the player has, or the one of the Mineshaft Guide if the API does not know. */
        private fun PlayerItems.usableLantern(): Lantern? {
            if (deployables == null || !inventoryApi) return MineshaftGuide.placedLantern
            return deployables.filter { it.location != "museum" }.mapNotNull { UpgradeCatalog.entries[it.id] }
                .mapNotNull { Lantern.fromStandName(it.name) }.maxByOrNull { it.speed }
        }

        /** Shards the API does not list have level 0. */
        private fun PlayerItems.shardLevels(): Map<String, Int> {
            if (shards == null) return emptyMap()
            return UpgradeCatalog.entries.values.filter { it.group == "shard" }.associate { it.shardName to (shards[it.id] ?: 0) }
        }

        /** The best accessory of every slot and what the pet holds. */
        private fun PlayerItems.activeAccessories(pet: Pet?): Map<String, CatalogEntry> {
            val petItem = pet?.entry?.let { entry -> pets.orEmpty().filter { it.id == entry.id }.maxByOrNull { it.level }?.heldItem }
            val ids = accessories.orEmpty().filter { it.isActive }.map { it.id } + petItem
            return ids.mapNotNull(UpgradeCatalog.entries::get).groupBy { it.slot }
                .mapValues { (_, tiers) -> tiers.maxBy { entry -> entry.stats.sumOf { it.value } } }
        }
    }
}
