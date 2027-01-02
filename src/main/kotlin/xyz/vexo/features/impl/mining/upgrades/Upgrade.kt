package xyz.vexo.features.impl.mining.upgrades

import xyz.vexo.utils.BazaarPrice
import xyz.vexo.utils.Lantern
import xyz.vexo.utils.PriceOptions
import xyz.vexo.utils.PriceUtils

/**
 * Something to buy next.
 *
 * @param key Identifies it in the list of obtained upgrades, e.g. "PERFECT_TOPAZ_GEM@DIVAN_HELMET#4".
 * @param place Only one upgrade per place is suggested.
 * @param note What it goes on or which level it is.
 * @param price Coins, null if the API has no price.
 * @param isScanned Whether `/vexo miningstats` notices it.
 * @param apply Ways to use it, e.g. in one or both loadouts.
 */
class Upgrade(
    val key: String,
    val place: String,
    val entry: CatalogEntry,
    val note: String,
    val price: Double?,
    val isScanned: Boolean,
    val apply: (UpgradeState) -> List<UpgradeState>
)

private val BUY_NOW = PriceOptions(bazaarPrice = BazaarPrice.SELL_OFFER, includeTaxes = false)

private fun List<CostPart>.price(): Double? = map { part ->
    part.coins + (part.priceId?.let { id -> PriceUtils.getPrice(id, BUY_NOW).takeIf { it > 0 }?.times(part.amount.toDouble()) ?: return null } ?: 0.0)
}.sum()

private fun CatalogEntry.price(rarity: String? = null): Double? =
    if (cost.isEmpty()) null else cost.price()?.plus(coinsByRarity[rarity] ?: 0.0)

private fun sum(prices: List<Double?>): Double? = if (null in prices) null else prices.filterNotNull().sum()

/** Every upgrade that changes something in this state. */
fun UpgradeState.findUpgrades(): List<Upgrade> {
    val catalog = UpgradeCatalog.entries.values
    val pieces = loadouts.flatMap { it.pieces.values }.distinctBy { it.item.id }
    return catalog.mapNotNull { entry ->
        when (entry.group) {
            "drill", "armor", "equipment" -> gearUpgrade(entry)
            "pet" -> petUpgrade(entry)
            "accessory", "petItem" -> accessoryUpgrade(entry)
            "buff" -> if (entry.slot == "DEPLOYABLE") lanternUpgrade(entry) else stackUpgrade(entry)
            "shard" -> shardUpgrade(entry)
            else -> null
        }
    } + pieces.flatMap(::itemUpgrades)
}

/** Equips something in the Mineshaft loadout, the spawning loadout or both. */
private fun UpgradeState.equip(change: Gear.() -> Gear) =
    listOf(copy(mining = mining.change(), spawning = spawning.change()), copy(mining = mining.change()), copy(spawning = spawning.change()))

private fun UpgradeState.gearUpgrade(entry: CatalogEntry): Upgrade? {
    if (loadouts.any { it.has(entry.id) }) return null
    storedGear(entry)?.let { return it }
    val replaced = loadouts.firstNotNullOfOrNull { it.pieces[entry.slot] }
    val piece = replaced?.movedTo(entry) ?: Piece(entry)
    return Upgrade(
        key = entry.id,
        place = entry.slot,
        entry = entry,
        note = if (piece.mounted.isEmpty() && piece.gems.isEmpty()) "" else "With the upgrades of your current one",
        price = sum(listOf(entry.price()) + piece.moveCosts()),
        isScanned = true
    ) { state -> state.equip { with(pieces[entry.slot]?.movedTo(entry) ?: Piece(entry)) } }
}

/** The item with what is on it already, if the player has it but does not wear it. */
private fun UpgradeState.storedGear(entry: CatalogEntry): Upgrade? {
    val stored = items.gear.orEmpty().filter { it.id == entry.id }
        .maxByOrNull { it.enchants.orEmpty().size + it.gems.orEmpty().size + it.drillParts.orEmpty().size } ?: return null
    val piece = stored.toPiece() ?: return null
    return Upgrade(entry.id, entry.slot, entry, stored.place, price = 0.0, isScanned = true) { state -> state.equip { with(piece) } }
}

/** A new item with everything of this one that fits on it. */
private fun Piece.movedTo(target: CatalogEntry): Piece {
    val left = gems.values.toMutableList()
    val movedGems = target.gemstoneSlots.withIndex().mapNotNull { (index, slot) ->
        left.firstOrNull { it.id in target.upgrades && slot.accepts(it.gem) }?.let { left.remove(it); index to it }
    }.toMap()
    val fresh = Piece(target)
    return fresh.copy(
        isRecombobulated = isRecombobulated && RECOMBOBULATOR in target.upgrades,
        mounted = mounted.filterValues { it.id in target.upgrades },
        gems = movedGems,
        unlockedSlots = fresh.unlockedSlots + movedGems.keys,
        polarvoidBooks = if (POLARVOID_BOOK in target.upgrades) polarvoidBooks else 0
    )
}

/**
 * Everything that has to be bought again for a new item, as far as it has a price. Drill parts and gems can be taken
 * off the old one.
 */
private fun Piece.moveCosts(): List<Double> {
    val boughtAgain = mounted.values.filter { it.group != "drillPart" || it.slot.endsWith("POWDER_COATING") }.map { it.price(rarity) }
    val slots = gems.keys.map { item.gemstoneSlots[it].unlockCost.price() }
    val recombobulator = if (isRecombobulated) listOf(UpgradeCatalog.entries[RECOMBOBULATOR]?.price()) else emptyList()
    val books = if (polarvoidBooks > 0) listOf(UpgradeCatalog.entries[POLARVOID_BOOK]?.price()?.times(polarvoidBooks)) else emptyList()
    return (boughtAgain + slots + recombobulator + books).filterNotNull()
}

private fun UpgradeState.petUpgrade(entry: CatalogEntry): Upgrade? {
    if (loadouts.any { it.pet?.name == entry.name }) return null
    val stored = items.pets.orEmpty().filter { it.id == entry.id }.maxByOrNull { it.level }
    val note = if (stored == null) "Profit at level 100, price of any level" else "Level ${stored.level}"
    val price = if (stored == null) entry.price() else 0.0
    return Upgrade(entry.id, entry.slot, entry, note, price, isScanned = true) { state ->
        state.equip { copy(pet = Pet(entry.name, stored?.level ?: 100, entry)) }
    }
}

private fun UpgradeState.accessoryUpgrade(entry: CatalogEntry): Upgrade? {
    if (owned[entry.slot]?.id == entry.id) return null
    val stored = items.accessories.orEmpty().firstOrNull { it.id == entry.id && !it.isActive }
    return Upgrade(entry.id, entry.slot, entry, stored?.place.orEmpty(), stored.priceOf(entry), isScanned = false) { state ->
        val withoutOld = state.plus(state.owned[entry.slot]?.stats.orEmpty(), times = -1)
        listOf(withoutOld.plus(entry.stats).copy(owned = state.owned + (entry.slot to entry)))
    }
}

private fun UpgradeState.lanternUpgrade(entry: CatalogEntry): Upgrade? {
    val bought = Lantern.fromStandName(entry.name)?.takeIf { it != lantern } ?: return null
    val stored = items.deployables.orEmpty().firstOrNull { it.id == entry.id }
    return Upgrade(entry.id, entry.slot, entry, stored?.place.orEmpty(), stored.priceOf(entry), isScanned = false) {
        listOf(it.copy(lantern = bought))
    }
}

/** Nothing for what the player has already. */
private fun StoredItem?.priceOf(entry: CatalogEntry) = if (this == null) entry.price() else 0.0

private fun UpgradeState.stackUpgrade(entry: CatalogEntry): Upgrade? {
    val number = (stacks[entry.id] ?: 0) + 1
    if (number > entry.maxStack) return null
    return Upgrade("${entry.id}#$number", entry.id, entry, "$number of ${entry.maxStack}", entry.price(), isScanned = false) { state ->
        listOf(state.plus(entry.stats).copy(stacks = state.stacks + (entry.id to number)))
    }
}

private fun UpgradeState.shardUpgrade(entry: CatalogEntry): Upgrade? {
    val shard = entry.shardName
    val level = (shards[shard] ?: return null) + 1
    if (level > entry.maxLevel) return null
    val price = entry.price()?.times(entry.shardsPerLevel.getOrElse(level - 1) { 1 })
    return Upgrade("${entry.id}#$level", entry.id, entry, "Level $level", price, isScanned = true) { state ->
        listOf(state.plus(entry.stats).copy(shards = state.shards + (shard to level)))
    }
}

private fun itemUpgrades(piece: Piece): List<Upgrade> = piece.item.upgrades.mapNotNull(UpgradeCatalog.entries::get).flatMap { entry ->
    when {
        entry.isGem -> piece.gemUpgrades(entry)
        entry.id == RECOMBOBULATOR -> if (piece.isRecombobulated) emptyList()
        else listOf(piece.upgrade(entry, entry.price()) { it.copy(isRecombobulated = true) })
        entry.id == POLARVOID_BOOK -> {
            val books = piece.polarvoidBooks + 1
            if (books > entry.maxStack) emptyList()
            else listOf(piece.upgrade(entry, entry.price(), "#$books") { it.copy(polarvoidBooks = books) })
        }
        piece.mounted[entry.slot]?.id == entry.id -> emptyList()
        else -> listOf(piece.upgrade(entry, entry.price(piece.rarity)) { it.copy(mounted = it.mounted + (entry.slot to entry)) })
    }
}

private fun Piece.gemUpgrades(gem: CatalogEntry): List<Upgrade> =
    item.gemstoneSlots.indices.filter { item.gemstoneSlots[it].accepts(gem.gem) && gems[it]?.id != gem.id }.map { index ->
        val unlockPrice = if (index in unlockedSlots) 0.0 else item.gemstoneSlots[index].unlockCost.price()
        upgrade(gem, sum(listOf(gem.price(), unlockPrice)), "#$index", place = "GEM#$index") {
            it.copy(gems = it.gems + (index to gem), unlockedSlots = it.unlockedSlots + index)
        }
    }

private fun Piece.upgrade(
    entry: CatalogEntry,
    price: Double?,
    number: String = "",
    place: String = entry.slot,
    change: (Piece) -> Piece
) = Upgrade("${entry.id}@${item.id}$number", "${item.id} $place", entry, "On ${item.name}", price, isScanned = true) { state ->
    listOf(state.changeItem(item.id, change))
}
