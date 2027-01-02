package xyz.vexo.features.impl.mining.upgrades

import xyz.vexo.utils.GearItem
import xyz.vexo.utils.MiningLoadout
import xyz.vexo.utils.MiningStat

const val RECOMBOBULATOR = "RECOMBOBULATOR_3000"
const val POLARVOID_BOOK = "POLARVOID_BOOK"
private val RARITIES = listOf("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE")

/**
 * A drill, armor or equipment piece with everything that is on it.
 *
 * @param mounted Parts, enchants, reforge and powder coating by their slot.
 * @param gems Gems by the index of their gemstone slot.
 * @param unlockedSlots Indices of the gemstone slots that are unlocked.
 */
data class Piece(
    val item: CatalogEntry,
    val isRecombobulated: Boolean = false,
    val mounted: Map<String, CatalogEntry> = emptyMap(),
    val gems: Map<Int, CatalogEntry> = emptyMap(),
    val unlockedSlots: Set<Int> = item.gemstoneSlots.indices.filter { item.gemstoneSlots[it].unlockCost.isEmpty() }.toSet(),
    val polarvoidBooks: Int = 0
) {
    val rarity: String
        get() {
            val index = RARITIES.indexOf(item.rarity) + if (isRecombobulated) 1 else 0
            return RARITIES[index.coerceIn(RARITIES.indices)]
        }

    val bonuses: List<StatBonus>
        get() = item.statsOn(rarity) + (mounted.values + gems.values).flatMap { it.statsOn(rarity) } + polarvoidBonuses()

    private fun polarvoidBonuses(): List<StatBonus> {
        val book = UpgradeCatalog.entries[POLARVOID_BOOK]?.takeIf { polarvoidBooks > 0 } ?: return emptyList()
        return book.stats.map { if (it.first) it else it.copy(value = it.value * polarvoidBooks) }
    }

    companion object {
        /** The piece a scanned item is, or null if it is not in the catalog. */
        fun of(scanned: GearItem): Piece? {
            val catalog = UpgradeCatalog.entries
            val item = catalog[scanned.id]?.takeIf { it.isGear }
                ?: catalog.values.filter { it.slot == scanned.slot && it.name in scanned.name }.maxByOrNull { it.name.length }
                ?: return null
            val upgrades = item.upgrades.mapNotNull(catalog::get)
            val enchantIds = scanned.enchants.map { (enchant, level) -> "ENCHANTMENT_${enchant.uppercase()}_$level" }
            val reforge = scanned.reforge.ifEmpty { scanned.name.substringBefore(' ') }
            val mounted = upgrades.filter {
                it.id in enchantIds || it.id in scanned.drillParts ||
                    it.group == "reforge" && it.name.equals(reforge, ignoreCase = true) ||
                    scanned.hasPowderCoating && it.slot.endsWith("POWDER_COATING")
            }
            val slotNames = gemSlotNames(item)
            return Piece(
                item = item,
                isRecombobulated = scanned.isRecombobulated,
                mounted = mounted.associateBy { it.slot },
                gems = slotNames.withIndex()
                    .mapNotNull { (index, name) -> scanned.gems[name]?.let(catalog::get)?.let { index to it } }.toMap(),
                unlockedSlots = slotNames.indices.filter {
                    item.gemstoneSlots[it].unlockCost.isEmpty() || slotNames[it] in scanned.unlockedGemSlots || slotNames[it] in scanned.gems
                }.toSet(),
                polarvoidBooks = scanned.polarvoidBooks
            )
        }

        /** Hypixel numbers the slots of each type: AMBER_0, JADE_0, AMBER_1. */
        private fun gemSlotNames(item: CatalogEntry): List<String> {
            val types = item.gemstoneSlots.map { it.type }
            return types.mapIndexed { index, type -> "${type}_${types.take(index).count { it == type }}" }
        }
    }
}

class Pet(val name: String, val level: Int, val entry: CatalogEntry?) {
    val bonuses get() = entry?.stats.orEmpty().map { it.copy(value = it.value * level / 100) }
}

/**
 * What one loadout has equipped.
 *
 * @param otherStats Stats of the worn items that are not in the catalog, by slot.
 */
data class Gear(
    val pieces: Map<String, Piece> = emptyMap(),
    val otherStats: Map<String, Map<MiningStat, Double>> = emptyMap(),
    val pet: Pet? = null
) {
    val drill get() = pieces["DRILL"]
    val bonuses get() = pieces.values.flatMap { it.bonuses } + pet?.bonuses.orEmpty()

    fun has(itemId: String) = pieces.values.any { it.item.id == itemId }

    fun with(piece: Piece) = copy(pieces = pieces + (piece.item.slot to piece), otherStats = otherStats - piece.item.slot)

    companion object {
        fun of(loadout: MiningLoadout): Gear {
            val scanned = loadout.gear.associateWith(Piece::of)
            val pet = loadout.pet?.let { name ->
                Pet(name, loadout.petLevel, UpgradeCatalog.entries.values.firstOrNull { it.group == "pet" && it.name == name })
            }
            return Gear(
                pieces = scanned.values.filterNotNull().associateBy { it.item.slot },
                otherStats = scanned.filterValues { it == null }.keys.associate { it.slot to it.stats },
                pet = pet
            )
        }
    }
}
