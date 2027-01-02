package xyz.vexo.features.impl.mining.upgrades

import xyz.vexo.utils.Location
import xyz.vexo.utils.MiningLoadout
import xyz.vexo.utils.MiningStat
import xyz.vexo.utils.ShaftGem

private const val BLUE_CHEESE = "GOBLIN_OMELETTE_BLUE_CHEESE"
private const val PENDANT_OF_DIVAN = "DIVAN_PENDANT"

/**
 * The scanned loadout with other gear on.
 *
 * @param old What was equipped during the scan.
 * @param extra Stats that come from neither gear nor pet, like accessories.
 * @param isMining Whether this is the loadout used inside Mineshafts.
 */
fun MiningLoadout.withGear(old: Gear, new: Gear, extra: Map<MiningStat, Double>, isMining: Boolean): MiningLoadout {
    val inShaft = isMining && location == Location.Mineshaft
    val newDrill = new.drill
    val hadOmelette = old.hasOmelette()
    val hasOmelette = new.hasOmelette()
    return copy(
        stats = MiningStat.entries.associateWith { stat ->
            val oldPercent = if (stat == MiningStat.MINING_FORTUNE) old.fortunePercent() else 0.0
            val newPercent = if (stat == MiningStat.MINING_FORTUNE) new.fortunePercent() else 0.0
            val withoutGear = stat(stat) / (1 + oldPercent / 100) - old.total(stat, inShaft, countPristine = false)
            ((withoutGear + new.total(stat, inShaft, countPristine = isMining) + (extra[stat] ?: 0.0)) * (1 + newPercent / 100))
                .coerceAtLeast(0.0)
        },
        perks = if (hadOmelette == hasOmelette) perks
        else perks.mapValues { (_, perk) -> perk.copy(bonusLevel = if (hasOmelette && perk.isUnlocked) 1 else 0) },
        pet = new.pet?.name,
        petLevel = new.pet?.level ?: 0,
        drill = newDrill?.let { "${it.reforgeName()} ${it.item.name}".trim() } ?: drill,
        drillEnchants = newDrill?.enchantLevels() ?: drillEnchants,
        fuelTank = if (newDrill == null) fuelTank else newDrill.mounted["DRILL_FUEL_TANK"]?.name?.removeSuffix(" Fuel Tank"),
        pendantOfDivan = new.has(PENDANT_OF_DIVAN) || pendantOfDivan && !old.has(PENDANT_OF_DIVAN),
        gemFortuneEquipment = gemFortuneEquipment - old.gemEquipment() + new.gemEquipment()
    )
}

private fun Gear.hasOmelette() = drill?.mounted?.values?.any { it.id == BLUE_CHEESE } == true

private fun Gear.fortunePercent() = bonuses.filter { it.stat == "MINING_FORTUNE_PERCENT" }.sumOf { it.value }

private fun Gear.gemEquipment(): Set<ShaftGem> =
    ShaftGem.entries.filter { gem -> bonuses.any { it.condition == "GEM_${gem.name}" } }.toSet()

private fun Piece.reforgeName() = mounted.values.firstOrNull { it.group == "reforge" }?.name.orEmpty()

private fun Piece.enchantLevels() =
    mounted.values.filter { it.group == "enchant" }.associate { it.name.substringBeforeLast(' ') to it.level }

/**
 * Sum of a stat that counts everywhere while mining gemstones. What the Mineshaft model adds on its own is left out:
 * everything on gemstones only, and the Mineshaft bonuses if the scan was not made in one, except for Pristine.
 */
private fun Gear.total(stat: MiningStat, inShaft: Boolean, countPristine: Boolean): Double {
    val gearStats = bonuses.filter { it.stat == stat.name && it.per == null }.filter {
        when (it.condition) {
            null, "DRILL" -> true
            "MINESHAFT" -> inShaft || countPristine && stat == MiningStat.PRISTINE
            else -> false
        }
    }
    return gearStats.sumOf { it.value } + otherStats.values.sumOf { it[stat] ?: 0.0 }
}
