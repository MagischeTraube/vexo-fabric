package xyz.vexo.utils

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Coin values used by [MineshaftCalculator]. Sell prices are after Bazaar tax. */
data class ShaftPrices(
    /** Coins per Fine gem when sold the best way (see [GemstonePrices.bestSell]). */
    val fine: Map<ShaftGem, Double>,
    val scrap: Double,
    val glossy: Double,
    val refinedMineral: Double
) {
    fun coinsPerFine(gem: ShaftGem): Double = fine[gem] ?: 0.0
}

/**
 * What mining blocks depends on in the tunnels as well as inside a shaft, once per loadout. Perk levels are the
 * effective ones (including the omelette level), 0 if the perk is locked or disabled. Stats are the scanned ones,
 * with the loadout's pet in them.
 */
data class LoadoutInputs(
    val miningSpeed: Double,
    val miningFortune: Double,
    val gemstoneFortune: Double,
    val pristine: Double,
    val miningSpeedBoost: Boolean,
    val omelette: Boolean,
    val coreOfTheMountain: Int,
    val professional: Int,
    val skyMall: Boolean,
    val flowstate: Int,
    val lapidary: Int,
    val gemDrill: Boolean,
    val fuelTankCut: Double,
    val gemFortuneEquipment: Set<ShaftGem> = emptySet()
)

/**
 * The buffs of Mineshaft Mayhem, every shaft rolls one of them.
 *
 * @param messagePart What the chat message of the buff contains.
 */
enum class MayhemBuff(private val messagePart: String) {
    ABILITY_COOLDOWN("Pickaxe Ability cooldown"),
    MINING_SPEED("Mining Speed"),
    MINING_FORTUNE("Mining Fortune"),
    COLD_RESISTANCE("Cold Resistance"),
    SCRAP_CHANCE("Suspicious Scrap chance");

    companion object {
        /** The buff a chat message announces, or null if it is no Mayhem message. */
        fun fromMessage(message: String): MayhemBuff? {
            if (!message.startsWith("MAYHEM! ") || !message.endsWith("from your Mineshaft Mayhem perk!") &&
                !message.endsWith("by your Mineshaft Mayhem perk!")
            ) return null
            return entries.firstOrNull { it.messagePart in message }
        }
    }
}

/**
 * Everything the model needs.
 *
 * Perks that decide what a shaft spawns with ([surveyor], [deadMansChest], [crystalline], [vanguardSeeker]) come
 * from the spawning loadout even though their effect shows inside the shaft, every other perk below comes from the
 * mining loadout.
 */
data class ShaftInputs(
    /** Loadout in the tunnels while spawning. */
    val spawning: LoadoutInputs,
    /** Loadout inside Mineshafts. */
    val mining: LoadoutInputs,
    val surveyor: Int,
    val deadMansChest: Int,
    val crystalline: Int,
    val vanguardSeeker: Int,
    /** Cold Resistance without Jerry's bonus, which [coldResistanceFactor] adds. */
    val coldResistance: Double,
    /** What the whole Cold Resistance is multiplied by: 1.1 with Jerry as mayor. */
    val coldResistanceFactor: Double = 1.0,
    val gemstoneSpread: Double,
    /** The mining stats were read in a Mineshaft: shaft-only bonuses (Golem's Iceborn, Steady Hand) are in them. */
    val scannedInShaft: Boolean,
    /** Glacite Golem level of the mining loadout, 0 with another pet. */
    val golemLevel: Int,
    val glacial: Boolean,
    val paleontologist: Int,
    /** Steady Hand perk level: +0.1 Gemstone Spread per level in Mineshafts. */
    val steadyHand: Int,
    /** Pendant of Divan (Tiered Bonus: Legacy): +2.5 Gemstone Spread in Mineshafts. */
    val pendantOfDivan: Boolean,
    val ragsToRiches: Int,
    val eagerAdventurer: Int,
    val noStoneUnturned: Int,
    /** Chance (0-1) of every Mayhem buff: equal ones for an average shaft, 1 for a known roll, empty without the perk. */
    val mayhem: Map<MayhemBuff, Double>,
    /** Fortunate Freezing event: +2 Mining Fortune per Cold. */
    val fortunateFreezing: Boolean = false,
    /** Cole's Mining Fiesta is active now (or forced). */
    val fiesta: Boolean,
    /** A Fiesta Flask is active now (only counts with [fiesta]). */
    val flask: Boolean,
    /** Refined Mind (Carnival shop): +2% Glossy and Refined Mineral chance per level during the Fiesta. */
    val refinedMind: Int,
    /** Fortunate Festivity (Carnival shop): +5 Mining Fortune per level during the Fiesta. */
    val fortunateFestivity: Int,
    val spawnGem: TunnelGem,
    /** Share of the pure block break rate you reach in the tunnels (0-1), like in profit trackers. */
    val spawnEfficiency: Double,
    /** Share of the pure block break rate you reach inside an average mineshaft (0-1), see [MineshaftType.efficiencyFactor]. */
    val shaftEfficiency: Double,
    val abyssalMiner: Int,
    val scrappy: Int,
    /** Bal shard (Deep Technique): +1% per level for +1 Pristine on a block. */
    val bal: Int,
    /** Littlefoot shard (Freezing Spread): +0.5 Gemstone Spread per (30 - level) Cold in Mineshafts. */
    val littlefoot: Int,
    /** Packrat shard (Fiesta Fortune): +5 Gemstone Fortune per level during the Mining Fiesta. */
    val packrat: Int,
    /** Scatha shard (Glossy Fortune): +1% Glossy chance per level, doubled by the Fiesta Flask. */
    val scatha: Int,
    /** Highest Frozen Corpse milestone reached (0-7), II and V give +10% chance for an extra corpse each. */
    val corpseMilestone: Int,
    val lanternSpeed: Double,
    val lanternFortune: Double,
    val lanternSpread: Double,
    val lapisLoot: Double,
    val prices: ShaftPrices
)

/**
 * Result of a mined shaft of one layout.
 *
 * @param baseCoins Coins of the whole shaft without corpses looted.
 * @param coinsPerCorpse What one more looted corpse adds through the Glacite Golem's Pristine.
 * @param seconds How long the shaft takes from the loop (time inside plus getting back to mining).
 */
class LayoutResult(val type: MineshaftType, val baseCoins: Double, val coinsPerCorpse: Double, val seconds: Double) {
    fun coins(corpses: Int): Double = baseCoins + corpses * coinsPerCorpse
}

/**
 * @param loopRate Coins per second of the best loop (spawning, skipping and mining every shaft worth it).
 * @param scrapFactor Suspicious Scrap chance multiplier of the perks, without the Mayhem buff.
 * @param results Every gem shaft with a known route.
 */
class ShaftModel(
    val loopRate: Double,
    val scrapFactor: Double,
    val results: Map<MineshaftType, LayoutResult>
) {
    /** Coins a mined shaft earns over spending its time in the loop instead. */
    fun gain(type: MineshaftType, corpses: Int): Double {
        val result = results.getValue(type)
        return result.coins(corpses) - loopRate * result.seconds
    }
}

object MineshaftCalculator {
    const val GEMS_PER_TIER = 80.0
    private const val ROUGH_PER_BLOCK = 4.0
    private const val GEM_EQUIPMENT_FORTUNE = 30.0
    private const val SECONDS_PER_COLD_STEP = 150.0
    private const val FASTER_PER_STEP = 0.25
    private const val SECONDS_PER_COLD = 5.0
    private const val FREEZE_COLD = 100.0
    private const val ABILITY_COOLDOWN = 120.0
    private const val THIRD_CORPSE_CHANCE = 0.5
    private const val LAPIS_CHANCE = 0.5
    private const val SETUP_SECONDS = 25.0
    private const val EXTRA_SECONDS_AFTER_MINED = 25.0
    private const val SKIP_SECONDS = 20.0
    private const val PITY_COUNTER = 2000
    private const val LAST_BLOCK_WEIGHT = 6.5
    private const val PICKOBULUS_HAND_SHARE = 0.2
    private const val NON_GEM_SHAFT_WEIGHT = 5.0

    /** Mayhem chances of an average shaft. */
    val AVERAGE_MAYHEM: Map<MayhemBuff, Double> = MayhemBuff.entries.associateWith { 1.0 / MayhemBuff.entries.size }
    private const val FREEZING_FORTUNE_PER_COLD = 2.0
    private const val GLACIAL_FORTUNE_PER_COLD = 2.0
    private const val MAYHEM_SPEED = 200.0
    private const val MAYHEM_FORTUNE = 100.0
    private const val MAYHEM_COLD_RESISTANCE = 10.0
    private const val MAYHEM_SCRAP = 0.05
    private const val SKY_MALL_CHANCE = 5.0 / 22.0
    private const val COLD_SPEED_LOSS = 0.005

    private val BOOST_MULTIPLIER = doubleArrayOf(3.0, 3.5, 4.0)
    private val BOOST_SECONDS = doubleArrayOf(10.0, 15.0, 20.0)

    private const val GOLEM_FORTUNE_PER_LEVEL = 1.0 // Iceborn, only in Mineshafts
    private const val GOLEM_PRISTINE_PER_CORPSE_PER_LEVEL = 0.01
    private const val BAL_PRISTINE_PER_LEVEL = 0.01
    private const val LITTLEFOOT_SPREAD = 0.5
    private const val LITTLEFOOT_BASE_COLD = 30
    private const val STEADY_HAND_SPREAD = 0.1
    private const val PENDANT_OF_DIVAN_SPREAD = 2.5
    private const val GLOSSY_CHANCE_PER_BREAKING_POWER = 0.0002
    private const val REFINED_MIND_PER_LEVEL = 0.02
    private const val SCATHA_GLOSSY_PER_LEVEL = 0.01
    private const val REFINED_MINERALS_PER_SPAWN = 0.5

    /** Cold over time: every 150 s the cold comes 25 % faster. */
    private class ColdTable(private val coldResistance: Double) {
        private val size = 40
        val start = DoubleArray(size) { it * SECONDS_PER_COLD_STEP }
        val perSecond = DoubleArray(size) { (1 + FASTER_PER_STEP * it) / (SECONDS_PER_COLD * (1 + coldResistance / 100)) }
        val coldAt = DoubleArray(size)
        val integral = DoubleArray(size)

        init {
            for (i in 1 until size) {
                coldAt[i] = coldAt[i - 1] + perSecond[i - 1] * SECONDS_PER_COLD_STEP
                integral[i] = integral[i - 1] + (coldAt[i - 1] + coldAt[i]) / 2 * SECONDS_PER_COLD_STEP
            }
        }

        private fun lastAtOrBelow(values: DoubleArray, x: Double): Int =
            values.indexOfLast { it <= x }.coerceAtLeast(0)

        fun timeAtCold(cold: Double): Double {
            val h = lastAtOrBelow(coldAt, cold)
            return start[h] + (cold - coldAt[h]) / perSecond[h]
        }

        /** Cold x seconds from the start until [time]. */
        fun integralAt(time: Double): Double {
            val h = lastAtOrBelow(start, time)
            val cold = coldAt[h] + perSecond[h] * (time - start[h])
            return integral[h] + (coldAt[h] + cold) / 2 * (time - start[h])
        }

        /** Seconds until you freeze, which ends the shaft. */
        val freezeSeconds = timeAtCold(FREEZE_COLD)

        /** Average Cold from the start until [time]. */
        fun averageUntil(time: Double): Double = if (time > 0) integralAt(time) / time else 0.0

        /** Share of the Mining Speed left on average: only the Cold above the Cold Resistance slows you down. */
        fun speedLeft(): Double {
            val threshold = min(coldResistance, FREEZE_COLD)
            val thresholdSeconds = timeAtCold(threshold)
            val coldAbove = integralAt(freezeSeconds) - integralAt(thresholdSeconds) - threshold * (freezeSeconds - thresholdSeconds)
            return 1 - COLD_SPEED_LOSS * coldAbove / freezeSeconds
        }
    }

    private const val MIN_BREAK_TICKS = 4.0
    private const val SPREAD_ROUNDS = 8

    private fun roundHalfUp(x: Double): Double = floor(x + 0.5)

    /** Fine gems one Rough drop is worth: Pristine turns 1 Rough into a Flawed (80 Rough) with [pristine]%. */
    private fun finesPerRough(pristine: Double): Double =
        (1 + (GEMS_PER_TIER - 1) * pristine / 100) / (GEMS_PER_TIER * GEMS_PER_TIER)

    /** Adds a corpse that spawns with [chance] and is Lapis with [LAPIS_CHANCE] to the Lapis count distribution. */
    private fun addCorpse(probs: DoubleArray, chance: Double) {
        val lapis = chance * LAPIS_CHANCE
        for (k in probs.lastIndex downTo 0) {
            probs[k] = probs[k] * (1 - lapis) + (if (k > 0) probs[k - 1] * lapis else 0.0)
        }
    }

    /**
     * Runs the model with what is known about the current shaft: its results use [current] and [fortunateFreezing],
     * while the loop it is compared to keeps the average of [i] without the event.
     *
     * @param i The inputs with the Mayhem chances of an average shaft.
     * @param current The buff the current shaft rolled, null if unknown (then the average counts for it too).
     * @param fortunateFreezing Whether Fortunate Freezing is active in the current shaft.
     * @return The model.
     */
    fun compute(i: ShaftInputs, current: MayhemBuff?, fortunateFreezing: Boolean): ShaftModel {
        val average = compute(i)
        if (current == null && !fortunateFreezing) return average
        val currentInputs = i.copy(
            mayhem = current?.let { mapOf(it to 1.0) } ?: i.mayhem,
            fortunateFreezing = fortunateFreezing
        )
        return ShaftModel(average.loopRate, average.scrapFactor, compute(currentInputs).results)
    }

    /**
     * Runs the model: every gem shaft is priced, and the loop mines every layout x Lapis count row that beats it,
     * best ones first. Mining in the tunnels uses the spawning loadout, everything inside a shaft the mining loadout.
     *
     * @param i The inputs.
     * @return The model.
     */
    fun compute(i: ShaftInputs): ShaftModel {
        val lapisChances = lapisChances(i)
        val shaft = ShaftMining(i)
        val results = MineshaftType.entries.filter { it.gem != null }.associateWith(shaft::result)
        val loopRate = bestLoopRate(skippedShaft(i, lapisChances), shaftRows(i, results, lapisChances))
        return ShaftModel(loopRate, scrapFactor(i), results)
    }

    private fun ShaftInputs.mayhemChance(buff: MayhemBuff): Double = mayhem[buff] ?: 0.0

    /** Suspicious Scrap chance multiplier of the perks, without the Mayhem buff. */
    private fun scrapFactor(i: ShaftInputs): Double =
        MineshaftUtils.scrapChanceMultiplier(i.noStoneUnturned, i.paleontologist, i.scrappy)

    /** What Cole's Mining Fiesta and the Fiesta Flask add, without the Fiesta nothing. */
    private class FiestaBonus(private val i: ShaftInputs) {
        private val flaskDrops = if (i.flask) MayorTracker.FLASK_DROP_CHANCE else 0.0
        private val glossyMultiplier: Double

        /** What all Mining Fortune is multiplied by. */
        val fortuneFactor = MayorTracker.fortuneFactor(i.fiesta, i.flask)
        val miningFortune = ifFiesta(i.fortunateFestivity * MayorTracker.FESTIVITY_FORTUNE_PER_LEVEL)
        val gemstoneFortune = ifFiesta(i.packrat * MayorTracker.PACKRAT_FORTUNE_PER_LEVEL)
        val refinedMultiplier = ifFiesta(1 + flaskDrops + i.refinedMind * REFINED_MIND_PER_LEVEL)

        init {
            glossyMultiplier = ifFiesta(refinedMultiplier + i.scatha * SCATHA_GLOSSY_PER_LEVEL * (1 + flaskDrops))
        }

        private fun ifFiesta(value: Double): Double = if (i.fiesta) value else 0.0

        /** Coins of Glossy Gemstones per mined block of [gem]: 0.02% per Breaking Power of the block. */
        fun glossyCoinsPerBlock(gem: ShaftGem): Double =
            gem.breakingPower * GLOSSY_CHANCE_PER_BREAKING_POWER * glossyMultiplier * i.prices.glossy
    }

    /** Speed, fortune and ability uptime of the loadout [l], with the Mayhem cooldown buff at a chance of [mayhemCooldown]. */
    private class Miner(i: ShaftInputs, l: LoadoutInputs, fiesta: FiestaBonus, mayhemCooldown: Double) {
        val miningFortune = (l.miningFortune + fiesta.miningFortune) * fiesta.fortuneFactor
        val gemFortune = l.gemstoneFortune + fiesta.gemstoneFortune
        private val gemFortuneEquipment = l.gemFortuneEquipment
        private val equipmentFortune = GEM_EQUIPMENT_FORTUNE * fiesta.fortuneFactor
        val pristine = l.pristine + i.bal * BAL_PRISTINE_PER_LEVEL
        val speed = l.miningSpeed + (if (l.skyMall) SKY_MALL_CHANCE * 100 else 0.0) + l.flowstate * 200.0
        private val gemSpeed = (if (l.professional > 0) 50.0 + l.professional * 5 else 0.0) + l.lapidary * 20.0 +
            (if (l.gemDrill) 800.0 else 0.0)

        private val boostLevel = (1 + (if (l.coreOfTheMountain >= 2) 1 else 0) + (if (l.omelette) 1 else 0)).coerceIn(1, 3)
        private val boostMultiplier = BOOST_MULTIPLIER[boostLevel - 1]
        private val boostUptime = boostUptime(
            cooldown = ABILITY_COOLDOWN * (1 - l.fuelTankCut) * (1 - i.abyssalMiner * 0.01),
            mayhemChance = mayhemCooldown,
            skyMallChance = if (l.skyMall) SKY_MALL_CHANCE else 0.0
        )

        /** Share of the time the ability is active, averaged over the Mayhem (-25%) and Sky Mall (-20%) cooldown buffs. */
        private fun boostUptime(cooldown: Double, mayhemChance: Double, skyMallChance: Double): Double {
            fun uptime(cut: Double) = min(1.0, BOOST_SECONDS[boostLevel - 1] / (cooldown * cut))
            return (1 - mayhemChance) * ((1 - skyMallChance) * uptime(1.0) + skyMallChance * uptime(0.8)) +
                mayhemChance * ((1 - skyMallChance) * uptime(0.75) + skyMallChance * uptime(0.75 * 0.8))
        }

        fun equipmentFortune(gem: ShaftGem): Double = if (gem in gemFortuneEquipment) equipmentFortune else 0.0

        /** Blocks per second on a gem of [strength], with and without the ability, scaled by [efficiency]. */
        fun breakRate(strength: Int, speed: Double, efficiency: Double): Double {
            fun ticks(s: Double) = max(MIN_BREAK_TICKS, roundHalfUp(strength * 30 / (s + gemSpeed)))
            val normal = ticks(speed)
            val boosted = min(normal, ticks(speed * boostMultiplier))
            return efficiency * 20 * (boostUptime / boosted + (1 - boostUptime) / normal)
        }
    }

    /** Mining the gem shafts with the mining loadout. */
    private class ShaftMining(private val i: ShaftInputs) {
        private val fiesta = FiestaBonus(i)
        private val miner = Miner(i, i.mining, fiesta, i.mayhemChance(MayhemBuff.ABILITY_COOLDOWN))
        private val cold = ColdTable(
            (i.coldResistance + i.mayhemChance(MayhemBuff.COLD_RESISTANCE) * MAYHEM_COLD_RESISTANCE) * i.coldResistanceFactor
        )
        private val setupSeconds = max(0.0, min(SETUP_SECONDS, cold.freezeSeconds))
        private val speed = (miner.speed + i.eagerAdventurer * 4.0 + i.mayhemChance(MayhemBuff.MINING_SPEED) * MAYHEM_SPEED +
            i.lanternSpeed) * cold.speedLeft()
        private val fortune = shaftFortune()
        private val spread = shaftSpread()
        private val pristineWithCorpse = miner.pristine + i.golemLevel * GOLEM_PRISTINE_PER_CORPSE_PER_LEVEL
        private val scrapFactor = scrapFactor(i) * (1 + i.mayhemChance(MayhemBuff.SCRAP_CHANCE) * MAYHEM_SCRAP)

        /** Seconds in the shaft at which Littlefoot's spread goes up by [LITTLEFOOT_SPREAD]: every (30 - level) Cold. */
        private val littlefootSeconds: List<Double> = run {
            val step = (LITTLEFOOT_BASE_COLD - i.littlefoot).toDouble()
            if (i.littlefoot <= 0) emptyList()
            else generateSequence(step) { it + step }.takeWhile { it < FREEZE_COLD }.map(cold::timeAtCold).toList()
        }

        /** Mining and Gemstone Fortune without the part that grows with the Cold (see [coldFortune]). */
        private fun shaftFortune(): Double {
            val golem = if (i.scannedInShaft) 0.0 else i.golemLevel * GOLEM_FORTUNE_PER_LEVEL
            val mayhem = i.mayhemChance(MayhemBuff.MINING_FORTUNE) * MAYHEM_FORTUNE
            val skyMall = if (i.mining.skyMall) SKY_MALL_CHANCE * 50 else 0.0
            val shaftOnly = i.ragsToRiches * 4.0 + golem + i.lanternFortune + mayhem + skyMall
            return miner.miningFortune + shaftOnly * fiesta.fortuneFactor + miner.gemFortune
        }

        /** Fortune of the Glacial reforge and Fortunate Freezing at [averageCold]. */
        private fun coldFortune(averageCold: Double): Double =
            (if (i.glacial) GLACIAL_FORTUNE_PER_COLD * averageCold else 0.0) +
                (if (i.fortunateFreezing) FREEZING_FORTUNE_PER_COLD * averageCold * fiesta.fortuneFactor else 0.0)

        /** Gemstone Spread without Littlefoot's part (see [littlefootSpread]). */
        private fun shaftSpread(): Double {
            val shaftOnly = if (i.scannedInShaft) 0.0
            else i.steadyHand * STEADY_HAND_SPREAD + (if (i.pendantOfDivan) PENDANT_OF_DIVAN_SPREAD else 0.0)
            return i.gemstoneSpread + shaftOnly + i.lanternSpread
        }

        /** Average Littlefoot spread while mining from [from] to [to] seconds in the shaft. */
        private fun littlefootSpread(from: Double, to: Double): Double =
            if (to <= from) 0.0 else littlefootSeconds.sumOf { max(0.0, to - max(it, from)) } * LITTLEFOOT_SPREAD / (to - from)

        private fun spreadFactor(from: Double, to: Double): Double = 1 + (spread + littlefootSpread(from, to)) / 100

        /** Seconds spent mining the route of [type], until it is done or you freeze. */
        private fun miningSeconds(type: MineshaftType, blocksPerSecond: Double): Double {
            if (blocksPerSecond <= 0) return 0.0
            val limit = max(0.0, cold.freezeSeconds - setupSeconds)
            var seconds = min(type.routeBlocks / blocksPerSecond, limit)
            repeat(SPREAD_ROUNDS) {
                val factor = spreadFactor(setupSeconds, setupSeconds + seconds)
                seconds = min(type.routeBlocks / (blocksPerSecond * factor), limit)
            }
            return seconds
        }

        /**
         * Mines the gem shaft [type]. Every point of Gemstone Spread is a 1% chance to break one more gem block.
         *
         * @param type The layout, which has to have a gem.
         * @return What it earns and how long it takes.
         */
        fun result(type: MineshaftType): LayoutResult {
            val gem = requireNotNull(type.gem)
            val blocksPerSecond = miner.breakRate(gem.strength, speed, min(1.0, i.shaftEfficiency * type.efficiencyFactor))
            val miningSeconds = miningSeconds(type, blocksPerSecond)
            val inside = setupSeconds + miningSeconds
            val blocks = miningSeconds * blocksPerSecond * spreadFactor(setupSeconds, inside)
            val rough = roughGems(blocks, fortune + miner.equipmentFortune(gem) + coldFortune(cold.averageUntil(inside)))

            fun gemCoins(pristine: Double) = rough * finesPerRough(pristine) * i.prices.coinsPerFine(gem)
            val scrapCoins = MineshaftUtils.expectedScraps(blocks, scrapFactor) * i.prices.scrap
            return LayoutResult(
                type = type,
                baseCoins = gemCoins(miner.pristine) + scrapCoins + blocks * fiesta.glossyCoinsPerBlock(gem),
                coinsPerCorpse = gemCoins(pristineWithCorpse) - gemCoins(miner.pristine),
                seconds = inside + EXTRA_SECONDS_AFTER_MINED
            )
        }
    }

    /** Rough gems that [blocks] drop with [fortune], before Pristine. */
    private fun roughGems(blocks: Double, fortune: Double): Double = blocks * ROUGH_PER_BLOCK * (1 + fortune / 100)

    /**
     * Chance of every number of Lapis corpses (the index) in a shaft. It has 2 corpses, a third with 50% and one more
     * with the extra corpse chance, each one is Lapis with 50%.
     */
    private fun lapisChances(i: ShaftInputs): DoubleArray {
        val milestones = listOf(2, 5).count { i.corpseMilestone >= it }
        val extraCorpse = min(1.0, i.deadMansChest * 0.005 + milestones * 0.1)
        val chances = DoubleArray(5).also { it[0] = 1.0 }
        listOf(1.0, 1.0, THIRD_CORPSE_CHANCE, extraCorpse).forEach { addCorpse(chances, it) }
        return chances
    }

    /** Something the loop does: what it earns and how long it takes. */
    private class Earning(val coins: Double, val seconds: Double)

    /** Spawning a shaft in the tunnels and skipping it after looting its Lapis corpses (a Vanguard shaft has none). */
    private fun skippedShaft(i: ShaftInputs, lapisChances: DoubleArray): Earning {
        val spawn = spawnShaft(i)
        val averageLapis = lapisChances.indices.sumOf { it * lapisChances[it] }
        val lapisCoins = i.lapisLoot * averageLapis * (1 - spawnChance(i, vanguardWeight(i), lastBlockWeight = 0.0))
        return Earning(spawn.coins + lapisCoins, spawn.seconds + SKIP_SECONDS)
    }

    /** Mining in the tunnels until a shaft spawns. */
    private fun spawnShaft(i: ShaftInputs): Earning {
        val gem = i.spawnGem.gem
        val fiesta = FiestaBonus(i)
        val miner = Miner(i, i.spawning, fiesta, mayhemCooldown = 0.0)
        val blocks = expectedBlocksPerSpawn(i.spawnGem.blockQuality, i.surveyor, i.spawning.coreOfTheMountain)
        val blocksPerSecond = miner.breakRate(gem.strength, miner.speed, i.spawnEfficiency)

        val gemCoins = roughGems(blocks, miner.miningFortune + miner.gemFortune + miner.equipmentFortune(gem)) * finesPerRough(miner.pristine) * i.prices.coinsPerFine(gem)
        val refinedCoins = REFINED_MINERALS_PER_SPAWN * fiesta.refinedMultiplier * i.prices.refinedMineral
        return Earning(
            coins = gemCoins + blocks * fiesta.glossyCoinsPerBlock(gem) + refinedCoins,
            seconds = if (blocksPerSecond > 0) blocks / blocksPerSecond else Double.MAX_VALUE
        )
    }

    private fun vanguardWeight(i: ShaftInputs): Double = 1 + i.vanguardSeeker * 0.01

    /**
     * Chance that a spawned shaft is the one with [weight]. Blocks mined by hand add [LAST_BLOCK_WEIGHT] for the gem
     * of the last block, Pickobulus does not.
     *
     * @param lastBlockWeight What the last block adds to this shaft: [LAST_BLOCK_WEIGHT] if it was its gem, else 0.
     */
    private fun spawnChance(i: ShaftInputs, weight: Double, lastBlockWeight: Double): Double {
        val totalWeight = ShaftGem.entries.size + NON_GEM_SHAFT_WEIGHT + i.vanguardSeeker * 0.01
        val handShare = if (i.spawning.miningSpeedBoost) 1.0 else PICKOBULUS_HAND_SHARE
        return handShare * (weight + lastBlockWeight) / (totalWeight + LAST_BLOCK_WEIGHT) + (1 - handShare) * weight / totalWeight
    }

    /** Chance that a spawned shaft has the gem of [type] and this layout out of [layouts]. */
    private fun layoutChance(i: ShaftInputs, type: MineshaftType, layouts: Set<MineshaftType>): Double {
        val gemChance = spawnChance(i, 1.0, if (type.gem == i.spawnGem.gem) LAST_BLOCK_WEIGHT else 0.0)
        val crystalChance = min(1.0, 0.25 + i.crystalline * 0.005)
        val (crystal, normal) = layouts.filter { it.gem == type.gem }.partition { it.isCrystal }
        return gemChance * when {
            type.isCrystal -> crystalChance
            crystal.isEmpty() -> 1.0 / normal.size
            else -> (1 - crystalChance) / normal.size
        }
    }

    /** A layout with a certain number of Lapis corpses, and how likely a spawned shaft is it. */
    private class ShaftRow(val chance: Double, val coins: Double, val seconds: Double) {
        val rate = if (seconds > 0) coins / seconds else 0.0
    }

    private fun shaftRows(i: ShaftInputs, results: Map<MineshaftType, LayoutResult>, lapisChances: DoubleArray): List<ShaftRow> =
        results.values.flatMap { result ->
            val chance = layoutChance(i, result.type, results.keys)
            lapisChances.mapIndexed { lapis, lapisChance -> ShaftRow(chance * lapisChance, result.coins(lapis), result.seconds) }
        }

    /**
     * Coins per second of the best loop: tries mining only the best row, the best two and so on, or none at all.
     *
     * @param skipped What every spawned shaft earns and takes, mined or not.
     * @param rows The shafts that can be mined.
     */
    private fun bestLoopRate(skipped: Earning, rows: List<ShaftRow>): Double {
        fun rateMining(mined: List<ShaftRow>) =
            (skipped.coins + mined.sumOf { it.chance * it.coins }) / (skipped.seconds + mined.sumOf { it.chance * it.seconds })
        return max(rateMining(emptyList()), rows.maxOfOrNull { row -> rateMining(rows.filter { it.rate >= row.rate }) } ?: 0.0)
    }

    /**
     * Expected blocks until a mineshaft spawns. The pity counter starts at 2000 and every block lowers it by its
     * pity value, each block spawns a shaft with a chance of (1 + Surveyor 0.75% per level + Core of the Mountain
     * 10% from level 9) / counter, so it is guaranteed once the counter runs out.
     */
    fun expectedBlocksPerSpawn(pity: Int, surveyor: Int, coreOfTheMountain: Int): Double {
        val bonus = 1 + surveyor * 0.0075 + (if (coreOfTheMountain >= 9) 0.10 else 0.0)
        var counter = PITY_COUNTER.toDouble()
        var notSpawned = 1.0
        var expected = 0.0
        while (notSpawned > 1e-9) {
            expected += notSpawned // this block gets mined
            val chance = if (counter <= 0) 1.0 else min(1.0, bonus / counter)
            notSpawned *= 1 - chance
            counter -= pity
        }
        return expected
    }
}
