package xyz.vexo.features.impl.mining

import xyz.vexo.utils.formatNumber
import xyz.vexo.utils.formatClock
import xyz.vexo.Vexo.mc
import xyz.vexo.config.SettingCategory
import xyz.vexo.config.impl.BooleanSetting
import xyz.vexo.config.impl.HudSetting
import xyz.vexo.config.impl.PriceSettings
import xyz.vexo.config.impl.SelectorOption
import xyz.vexo.config.impl.SelectorSetting
import xyz.vexo.config.impl.SliderSetting
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ChatMessageEvent
import xyz.vexo.events.impl.ClientTickEvent
import xyz.vexo.events.impl.HudRenderEvent
import xyz.vexo.events.impl.WorldJoinEvent
import xyz.vexo.features.Module
import xyz.vexo.hud.MoveActiveHudsGui
import xyz.vexo.hud.PreviewSegment
import xyz.vexo.utils.CorpseLoot
import xyz.vexo.utils.CorpseType
import xyz.vexo.utils.FossilData
import xyz.vexo.utils.GemstonePrices
import xyz.vexo.utils.Lantern
import xyz.vexo.utils.LanternTracker
import xyz.vexo.utils.LoadoutInputs
import xyz.vexo.utils.Location
import xyz.vexo.utils.LocationUtils
import xyz.vexo.utils.MineshaftCalculator
import xyz.vexo.utils.MineshaftType
import xyz.vexo.utils.MayhemBuff
import xyz.vexo.utils.MayorState
import xyz.vexo.utils.ConsumableTracker
import xyz.vexo.utils.ConsumableTracker.Consumable
import xyz.vexo.utils.MayorTracker
import xyz.vexo.utils.MineshaftUtils
import xyz.vexo.utils.MiningLoadout
import xyz.vexo.utils.MiningStat
import xyz.vexo.utils.MiningStats
import xyz.vexo.utils.MiningUtils
import xyz.vexo.utils.PriceOptions
import xyz.vexo.utils.PriceUtils
import xyz.vexo.utils.ShaftGem
import xyz.vexo.utils.ShaftInputs
import xyz.vexo.utils.ShaftModel
import xyz.vexo.utils.ShaftPrices
import xyz.vexo.utils.TunnelGem
import xyz.vexo.utils.formatCoins
import xyz.vexo.utils.renderString

/**
 * Multi line HUD in Glacite Mineshafts: whether the shaft is worth mining, corpses, fossil, scrap, mob kills
 * and lantern. Every line can be turned off.
 */
object MineshaftGuide : Module(
    name = "Mineshaft Guide",
    description = "Shows what to do in a Glacite Mineshaft: mine or leave, fossil, corpses, scrap, kills and lantern. Needs /vexo miningstats",
    toggled = false
) {
    private enum class PlacedLantern(override val displayName: String, val lantern: Lantern?) : SelectorOption {
        NONE("None", null),
        WILL_O_WISP("Will-o'-wisp", Lantern.WILL_O_WISP),
        GLACITE("Glacite Lantern", Lantern.GLACITE)
    }

    /** Which mayor the calculation assumes: the one [MayorTracker] found, or a fixed one. */
    private enum class MayorChoice(override val displayName: String) : SelectorOption {
        AUTO("Auto Detect"),
        COLE_FIESTA("Cole (Mining Fiesta)"),
        JERRY("Jerry"),
        JERRY_COLE_FIESTA("Jerry + Cole (Mining Fiesta)"),
        NONE("None")
    }

    /** Whether the calculation counts a Fiesta Flask: as [ConsumableTracker] detects it, or fixed. */
    private enum class FlaskChoice(override val displayName: String) : SelectorOption {
        AUTO("Auto"),
        FORCE_ON("Force On"),
        FORCE_OFF("Force Off")
    }

    private const val LINE_HEIGHT = 9
    private const val SECONDS_PER_HOUR = 3600.0

    /** Shown instead of the guide until `/vexo miningstats` was run. */
    private val NO_SCAN_LINES = listOf(
        "§c§lNo mining stats scanned",
        "§eRun §f/vexo miningstats §ein the Dwarven Mines",
        "§eIt reads your spawning and your Mineshaft loadout.",
        "§7Redo it whenever you change your setup."
    )
    private const val FOSSIL_ESSENCE_PER_BLOCK = 6.0 // 4-8 per fossil block
    private const val FOSSIL_ESSENCE_ID = "ESSENCE_FOSSIL"
    private const val SCRAP_ID = "SUSPICIOUS_SCRAP"
    private const val GLOSSY_ID = "GLOSSY_GEMSTONE"
    private const val REFINED_MINERAL_ID = "REFINED_MINERAL"
    private val KEY_CORPSES = listOf(CorpseType.UMBER, CorpseType.TUNGSTEN)
    private const val SCRAP_MAYHEM_BUFF = 1.05

    /** Cut Loose: Cold Resistance per level for every Mineshaft kill, up to 10 of them. */
    private const val CUT_LOOSE_PER_LEVEL = 0.5
    private const val CUT_LOOSE_MAX_STACKS = 10
    private const val COLD_POTION_RESISTANCE = 10.0

    private val fuelTankCuts = mapOf(
        "Mithril-Infused" to 0.02, "Titanium-Infused" to 0.04, "Gemstone" to 0.06, "Perfectly-Cut" to 0.10
    )

    private val displayCategory = SettingCategory("Display")
    private val decisionCategory = SettingCategory("Decision", parent = displayCategory)
    private val fossilCategory = SettingCategory("Fossil", parent = displayCategory)
    private val shaftCategory = SettingCategory("Shaft Contents", parent = displayCategory)
    private val progressCategory = SettingCategory("Progress", parent = shaftCategory)
    private val calculationCategory = SettingCategory("Calculation")
    private val efficiencyCategory = SettingCategory("Efficiency", parent = calculationCategory)
    private val priceCategory = SettingCategory("Prices", parent = calculationCategory)
    private val fiestaCategory = SettingCategory("Mayor & Fiesta")
    private val carnivalCategory = SettingCategory("Carnival Shop", parent = fiestaCategory)
    private val coldCategory = SettingCategory("Cold Resistance")
    private val coldBonusCategory = SettingCategory("Bonuses", parent = coldCategory)

    private val hud by HudSetting(
        name = "Move HUD",
        description = "Position of the Mineshaft Guide",
        defaultText = "Mineshaft Guide"
    )

    private val showDecision by BooleanSetting("Mine or Leave", "Whether mining this shaft is worth it", true)
        .category(decisionCategory)

    private val showLoopRate by BooleanSetting(
        "Loop Profit per Hour",
        "Next to the verdict: what the loop earns per hour in theory (spawning shafts, skipping and mining every one " +
            "worth it, as the model assumes it)",
        true
    ).apply { dependsOn { showDecision } }.category(decisionCategory)

    private val showKeyCorpses by BooleanSetting(
        "Key Corpses",
        "Below Mine or Leave: how much opening each Umber / Tungsten corpse would add to your profit (not part of " +
            "the decision).",
        true
    ).apply { dependsOn { showDecision } }.category(decisionCategory)
    private val showFossil by BooleanSetting("Fossil Left", "Fossil blocks left", true).category(fossilCategory)
    private val showFossilProfit by BooleanSetting("Fossil Profit", "What the whole fossil's Fossil Essence (4-8 per block) sells for", true)
        .apply { dependsOn { showFossil } }.category(fossilCategory)
    private val showCorpses by BooleanSetting("Corpses", "Every corpse of the shaft with LOOTED / NOT LOOTED", true)
        .category(shaftCategory)
    private val showScrap by BooleanSetting("Scrap", "Suspicious Scrap found and the chance for the next one", true)
        .category(shaftCategory)
    private val showKills by BooleanSetting("Mob Kills", "Shaft mobs killed of the 10 needed", true)
        .category(progressCategory)
    private val showLantern by BooleanSetting("Lantern", "Time left of the lantern", true).category(progressCategory)

    private val spawnGem by SelectorSetting(
        "Spawn Gem",
        "The gem you mine in the tunnels. Your last block decides the shaft, so this gem's shaft is much more likely",
        TunnelGem.ONYX
    ).category(calculationCategory)
    private val shaftEfficiency by SliderSetting(
        "Mineshaft Efficiency",
        "Share of the pure block break rate you reach inside an average shaft (walking, aiming). Every layout adjusts it a bit for its route.",
        0.75, 0.1, 1.0, 0.01
    ).category(efficiencyCategory)

    private val spawnEfficiency by SliderSetting(
        "Spawning Efficiency",
        "Share of the pure block break rate you reach in the tunnels while spawning.",
        0.8, 0.1, 1.0, 0.01
    ).category(efficiencyCategory)

    private val priceSettings = PriceSettings(
        npcOnlyOption = true,
        npcOnlyDescription = "Sell everything to NPCs. Otherwise the NPC is still used where it pays more than the Bazaar"
    ).category(priceCategory)
    private val pricing: PriceOptions get() = priceSettings.options

    private val mayorChoice by SelectorSetting(
        "Mayor",
        "Auto Detect: use the mayor in office (it cannot detect Jerry with Cole as minister, " +
            "choose Jerry + Cole for that).",
        MayorChoice.AUTO
    ).category(fiestaCategory)
    private val useFlask by SelectorSetting(
        "Fiesta Flask",
        "Fiesta Flask: another +25% Mining Fortune and 2x Glossy / Refined Mineral chance, only during the Fiesta.",
        FlaskChoice.AUTO
    ).category(fiestaCategory)

    private val refinedMind by SliderSetting(
        "Refined Mind",
        "Carnival shop level: +2% Glossy and Refined Mineral chance per level during the Fiesta",
        0.0, 0.0, 5.0, 1.0
    ).category(carnivalCategory)
    private val fortunateFestivity by SliderSetting(
        "Fortunate Festivity",
        "Carnival shop level: +5 Mining Fortune per level during the Fiesta",
        0.0, 0.0, 5.0, 1.0
    ).category(carnivalCategory)

    /** Fortunate Festivity level set in the settings. */
    val fortunateFestivityLevel: Int get() = fortunateFestivity.toInt()

    /** The mayor the calculation counts: the one in office, or the one chosen in the settings. */
    fun selectedMayor(): MayorState = when (mayorChoice) {
        MayorChoice.AUTO -> MayorTracker.state
        MayorChoice.COLE_FIESTA -> MayorState.COLE_FIESTA
        MayorChoice.JERRY -> MayorState.JERRY
        MayorChoice.JERRY_COLE_FIESTA -> MayorState.JERRY_COLE_FIESTA
        MayorChoice.NONE -> MayorState.NONE
    }

    /** Whether Cole's Mining Fiesta counts. */
    fun isFiestaActive(): Boolean = selectedMayor().hasFiesta

    /**
     * Whether a Fiesta Flask counts, detected by the [ConsumableTracker] or as set in the settings; it does
     * nothing without the Fiesta.
     *
     * @param fiesta Whether the Fiesta is active, by default as [isFiestaActive] says.
     */
    fun isFlaskActive(fiesta: Boolean = isFiestaActive()): Boolean =
        fiesta && when (useFlask) {
            FlaskChoice.AUTO -> ConsumableTracker.isFlaskActive
            FlaskChoice.FORCE_ON -> true
            FlaskChoice.FORCE_OFF -> false
        }

    private val lantern by SelectorSetting(
        "Lantern",
        "Lantern you usually place",
        PlacedLantern.WILL_O_WISP
    ).category(coldCategory)

    private val cutLoose by SliderSetting(
        "Cut Loose",
        "Fossil Essence Shop: Level of the Cut Loose perk",
        0.0, 0.0, 5.0, 1.0
    ).category(coldBonusCategory)

    private val coldPotion by BooleanSetting(
        "Cold Resistance 4 Potion",
        "You can use a Cold Resistance 4 Potion in Mineshafts (+10 Cold Resistance)",
        false
    ).category(coldBonusCategory)

    private var lines: List<String> = emptyList()
    private var model: ShaftModel? = null
    private var corpseProfits: Map<CorpseType, Double> = emptyMap()
    private var tick = 0

    /** Mayhem buff of the current shaft, null until its chat message came. */
    private var mayhemBuff: MayhemBuff? = null

    /** Whether [model] was computed with Fortunate Freezing. */
    private var modelFreezing = false

    /** Average coins one corpse of [type] makes after its key (see [CorpseLoot]), 0 until prices are loaded. */
    fun corpseProfit(type: CorpseType): Double = corpseProfits[type] ?: 0.0

    /** Profit of every corpse type. */
    private fun computeCorpseProfits(): Map<CorpseType, Double> {
        val stats = MiningUtils.miningStats
        val extraRoll = CorpseLoot.extraRollChance(stats?.mining?.perk("Gifts from the Departed") ?: 0, stats?.corpseMilestone ?: 0)
        val keyPrice = { id: String -> PriceUtils.getPrice(id, pricing.copy(npc = false)).coerceAtLeast(0).toDouble() }
        return CorpseType.entries.associateWith { CorpseLoot.profit(it, extraRoll, ::lootPrice, keyPrice) }
    }

    /** Sell price of a loot item; gemstones go through [GemstonePrices.gemPrice] to skip implausible tiers. */
    private fun lootPrice(id: String): Double = GemstonePrices.lootPrice(id, pricing)

    @EventHandler
    fun onWorldJoin(event: WorldJoinEvent) {
        mayhemBuff = null
        model = null
    }

    @EventHandler
    fun onChat(event: ChatMessageEvent) {
        mayhemBuff = MayhemBuff.fromMessage(event.unformattedMessage.trim()) ?: return
        model = null
    }

    /**
     * Cold Resistance for a whole shaft: the scanned one plus what the scan does not have. Mayhem and Jerry are
     * missing here, the model adds them.
     *
     * @param mining The scanned Mineshaft loadout.
     * @param placed The lantern chosen in the settings, null for none.
     */
    private fun coldResistance(mining: MiningLoadout, placed: Lantern?): Double =
        mining.stat(MiningStat.COLD_RESISTANCE) +
            cutLoose * CUT_LOOSE_PER_LEVEL * CUT_LOOSE_MAX_STACKS +
            (placed?.coldResistance ?: 0.0) +
            (if (coldPotion) COLD_POTION_RESISTANCE else 0.0)

    private fun prices() = ShaftPrices(
        fine = ShaftGem.entries.associateWith { GemstonePrices.bestSell(it, pricing).coinsPerFine },
        scrap = GemstonePrices.sellPrice(SCRAP_ID, pricing),
        glossy = GemstonePrices.sellPrice(GLOSSY_ID, pricing),
        refinedMineral = GemstonePrices.sellPrice(REFINED_MINERAL_ID, pricing)
    )

    private fun MiningLoadout.toInputs(inShaft: Boolean) = LoadoutInputs(
        miningSpeed = stat(MiningStat.MINING_SPEED),
        miningFortune = stat(MiningStat.MINING_FORTUNE) +
            if (ConsumableTracker.isActive(Consumable.FILET_O_FORTUNE)) ConsumableTracker.FILET_FORTUNE else 0.0,
        gemstoneFortune = stat(MiningStat.GEMSTONE_FORTUNE),
        pristine = stat(MiningStat.PRISTINE) +
            if (inShaft && ConsumableTracker.isActive(Consumable.CHILLED_PRISTINE_POTATO)) ConsumableTracker.POTATO_PRISTINE else 0.0,
        miningSpeedBoost = perks["Pickobulus"]?.enabled != true,
        omelette = perks.values.any { it.bonusLevel > 0 },
        coreOfTheMountain = perks["Core of the Mountain"]?.level ?: 0,
        professional = perk("Professional"),
        skyMall = perk("Sky Mall") > 0,
        flowstate = enchant("Flowstate"),
        lapidary = enchant("Lapidary"),
        gemDrill = isGemstoneDrill,
        fuelTankCut = fuelTank?.let(fuelTankCuts::get) ?: 0.0,
        gemFortuneEquipment = gemFortuneEquipment
    )

    /** Lantern chosen in the settings, null for none. */
    val placedLantern: Lantern? get() = lantern.lantern

    /** What the loop earns per hour with other stats and another lantern, at the current prices and settings. */
    fun createProfitCalculator(): (MiningStats, Lantern?) -> Double {
        val prices = prices()
        val lapisLoot = computeCorpseProfits()[CorpseType.LAPIS] ?: 0.0
        return { stats, placed ->
            inputs(prices, stats, placed, lapisLoot)?.let { MineshaftCalculator.compute(it).loopRate * SECONDS_PER_HOUR } ?: 0.0
        }
    }

    private fun inputs(prices: ShaftPrices, stats: MiningStats, placed: Lantern?, lapisLoot: Double): ShaftInputs? {
        val spawning = stats.spawning ?: return null
        val mining = stats.mining ?: return null
        return ShaftInputs(
            spawning = spawning.toInputs(inShaft = false),
            mining = mining.toInputs(inShaft = true),
            // Rolled when the shaft spawns, so the tree you spawn with counts
            surveyor = spawning.perk("Surveyor"),
            deadMansChest = spawning.perk("Dead Man's Chest"),
            crystalline = spawning.perk("Crystalline", withOmelette = false),
            vanguardSeeker = spawning.perk("Vanguard Seeker", withOmelette = false),
            coldResistance = coldResistance(mining, placed),
            coldResistanceFactor = MayorTracker.coldResistanceFactor(selectedMayor()),
            gemstoneSpread = mining.stat(MiningStat.GEMSTONE_SPREAD),
            scannedInShaft = mining.location == Location.Mineshaft,
            golemLevel = mining.golemLevel,
            glacial = mining.isGlacial,
            paleontologist = mining.enchant("Paleontologist"),
            steadyHand = mining.perk("Steady Hand"),
            pendantOfDivan = mining.pendantOfDivan,
            ragsToRiches = mining.perk("Rags to Riches"),
            eagerAdventurer = mining.perk("Eager Adventurer"),
            noStoneUnturned = mining.perk("No Stone Unturned"),
            mayhem = if (mining.perk("Mineshaft Mayhem") > 0) MineshaftCalculator.AVERAGE_MAYHEM else emptyMap(),
            fiesta = isFiestaActive(),
            flask = isFlaskActive(),
            refinedMind = refinedMind.toInt(),
            fortunateFestivity = fortunateFestivity.toInt(),
            spawnGem = spawnGem,
            spawnEfficiency = spawnEfficiency,
            shaftEfficiency = shaftEfficiency,
            abyssalMiner = stats.shard("Abyssal Miner"),
            scrappy = stats.shard("Scrappy"),
            bal = stats.shard("Bal"),
            littlefoot = stats.shard("Littlefoot"),
            packrat = stats.shard("Packrat"),
            scatha = stats.shard("Scatha"),
            corpseMilestone = stats.corpseMilestone ?: 0,
            lanternSpeed = placed?.speed ?: 0.0,
            lanternFortune = placed?.fortune ?: 0.0,
            lanternSpread = placed?.spread ?: 0.0,
            lapisLoot = lapisLoot,
            prices = prices
        )
    }

    @EventHandler
    fun onTick(event: ClientTickEvent) {
        if (++tick % 10 != 0) return
        if (MiningUtils.miningStats == null) {
            lines = if (LocationUtils.isIn(Location.Mineshaft, Location.DwarvenMines)) NO_SCAN_LINES else emptyList()
            return
        }
        if (!LocationUtils.isIn(Location.Mineshaft)) {
            lines = emptyList()
            return
        }
        val freezing = MineshaftUtils.fortunateFreezingActive
        if (model == null || freezing != modelFreezing || tick % 100 == 0) {
            modelFreezing = freezing
            corpseProfits = runCatching(::computeCorpseProfits).getOrDefault(emptyMap())
            model = runCatching {
                MiningUtils.miningStats?.let { inputs(prices(), it, placedLantern, corpseProfit(CorpseType.LAPIS)) }
                    ?.let { MineshaftCalculator.compute(it, mayhemBuff, freezing) }
            }.getOrNull()
        }
        lines = buildLines()
    }

    private fun buildLines(): List<String> {
        val type = LocationUtils.mineshaftType
        val layout = type?.takeIf { it.gem != null }
        val model = model
        val result = mutableListOf<String>()

        if (showDecision) result += decisionLines(type, layout, model)

        val fossil = FossilData.active
        if (showFossil && fossil != null) {
            var line = "§bFossil: §f${FossilData.presentCount}§7/${FossilData.totalCount} blocks left"
            if (showFossilProfit) {
                val left = FossilData.presentCount * FOSSIL_ESSENCE_PER_BLOCK
                val price = GemstonePrices.sellPrice(FOSSIL_ESSENCE_ID, pricing)
                line += if (price > 0) " §7(§f${formatCoins(left * price)}§7)"
                else " §7(~§f${left.toInt()}§7 Essence)"
            }
            result += line
        }

        if (showCorpses) {
            val corpses = MineshaftUtils.corpses.sortedWith(compareBy({ it.opened }, { it.type.ordinal }))
            if (corpses.isEmpty()) result += "§7Corpses: none found yet"
            corpses.forEach { corpse ->
                val status = if (corpse.opened) "§aLOOTED" else "§cNOT LOOTED"
                val value = if (corpse.opened) "" else {
                    val profit = corpseProfit(corpse.type)
                    " ${if (profit >= 0) "§a" else "§c"}${signed(profit)}"
                }
                result += "- ${corpseColor(corpse.type)}${corpse.type.displayName}: $status$value"
            }
        }

        if (showScrap) {
            val factor = (model?.scrapFactor ?: 1.0) * (if (mayhemBuff == MayhemBuff.SCRAP_CHANCE) SCRAP_MAYHEM_BUFF else 1.0)
            val next = MineshaftUtils.nextScrapChanceDenominator() / factor
            result += "§eScrap: §f${MineshaftUtils.scrapCount} §7(next 1/${formatNumber(next, 0, grouping = true)})"
        }

        if (showKills) {
            val kills = MineshaftUtils.mineshaftMobKills
            val color = if (MineshaftUtils.hasEnoughMobKills) "§a" else "§c"
            result += "§cKills: $color$kills§7/${MineshaftUtils.REQUIRED_MOB_KILLS}"
        }

        if (showLantern) {
            val active = LanternTracker.active?.takeIf { LanternTracker.isActive }
            result += if (active != null) {
                val seconds = LanternTracker.remaining.inWholeSeconds
                "${active.displayName} §e${formatClock(seconds, showHours = false)}"
            } else "§cLantern: inactive"
        }
        return result
    }

    /**
     * Mine if the shaft earns more than the loop (spawning and skipping) does in the same time. Only the Lapis
     * corpses count, as every one of them gets looted, what a key corpse would add is shown below instead.
     *
     * @param type The current shaft, null if unknown.
     * @param layout The current shaft if it is a gem shaft the model knows.
     * @param model The model, null until prices and stats are there.
     * @return The verdict line, and the key corpse line if turned on.
     */
    private fun decisionLines(type: MineshaftType?, layout: MineshaftType?, model: ShaftModel?): List<String> = when {
        type == null -> listOf("§7Shaft: §funknown")
        layout == null -> listOf(nonGemLine(type))
        model == null -> listOf("§cNo prices yet")
        else -> {
            val pristinePerCorpse = model.results.getValue(layout).coinsPerCorpse
            val gain = model.gain(layout, MineshaftUtils.corpseCount(CorpseType.LAPIS))
            val mine = gain > 0
            val verdict = if (mine) "§a§lMINE" else "§c§lLEAVE"
            val perHour = if (showLoopRate) " §7(loop §f${formatCoins(model.loopRate * SECONDS_PER_HOUR)}§7/h)" else ""
            listOf("$verdict §7${signed(gain)} vs loop$perHour") +
                (if (showKeyCorpses) keyCorpseLine(mine, pristinePerCorpse) else emptyList())
        }
    }

    /**
     * How much opening each unopened key corpse would add to the profit: its loot minus the key,
     * e.g. "If mined: open Umber +0.3M, skip Tungsten -0.1M".
     *
     * @param mine Whether the shaft gets mined; then the Golem's extra Pristine for the rest of it counts too.
     * @param pristinePerCorpse Coins one more looted corpse adds through the Golem's Pristine.
     */
    private fun keyCorpseLine(mine: Boolean, pristinePerCorpse: Double): List<String> {
        val parts = KEY_CORPSES.filter { MineshaftUtils.unopenedCorpseCount(it) > 0 }.map { t ->
            val value = corpseProfit(t) + if (mine) pristinePerCorpse else 0.0
            if (value > 0) "§aopen ${t.displayName} ${signed(value)}" else "§cskip ${t.displayName} ${signed(value)}"
        }
        if (parts.isEmpty()) return emptyList()
        return listOf("§7${if (mine) "If mined" else "If left"}: " + parts.joinToString("§7, "))
    }

    private fun nonGemLine(type: MineshaftType): String = when (type) {
        MineshaftType.FAIR_1 -> {
            val profit = corpseProfit(CorpseType.VANGUARD)
            if (profit > 0) "§b§lVANGUARD §7loot it §a${signed(profit)}§7, then leave"
            else "§b§lVANGUARD §7key not worth it §c${signed(profit)}"
        }
        else -> "§7No gem shaft: §floot corpses and leave"
    }

    private fun corpseColor(type: CorpseType) = when (type) {
        CorpseType.LAPIS -> "§9"
        CorpseType.UMBER -> "§6"
        CorpseType.TUNGSTEN -> "§7"
        CorpseType.VANGUARD -> "§b"
    }

    private fun signed(value: Double) = (if (value >= 0) "+" else "") + formatCoins(value)

    private fun previewLines(): List<String> = buildList {
        if (showDecision) add("§a§lMINE §7+1.25M vs loop" + if (showLoopRate) " §7(loop §f68.5M§7/h)" else "")
        if (showDecision && showKeyCorpses) add("§7If mined: §aopen Tungsten +210.0k§7, §cskip Umber -90.0k")
        if (showFossil) add("§bFossil: §f23§7/40 blocks left" + if (showFossilProfit) " §7(§f215.3k§7)" else "")
        if (showCorpses) {
            add("- §9Lapis: §cNOT LOOTED §a+200.0k")
            add("- §9Lapis: §aLOOTED")
            add("- §6Umber: §cNOT LOOTED §c-600.0k")
        }
        if (showScrap) add("§eScrap: §f2 §7(next 1/650)")
        if (showKills) add("§cKills: §c7§7/10")
        if (showLantern) add("§6§lWill-o'-wisp §e4:58")
    }

    @EventHandler
    fun onRender(event: HudRenderEvent) {
        val preview = previewLines()
        hud.text = preview.joinToString("\n")
        hud.preview = preview.mapIndexed { i, text -> PreviewSegment(text, 0, i * LINE_HEIGHT, 0xFFFFFF) }
        if (mc.gui.screen() is MoveActiveHudsGui) return

        val scale = hud.scale
        lines.forEachIndexed { i, text ->
            renderString(event.context, text, hud.x.toFloat(), hud.y + i * LINE_HEIGHT * scale, scale)
        }
    }
}
