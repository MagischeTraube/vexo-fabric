package xyz.vexo.features.impl.mining

import kotlin.math.min
import xyz.vexo.Vexo.mc
import xyz.vexo.config.impl.BooleanSetting
import xyz.vexo.config.impl.HudSetting
import xyz.vexo.config.impl.PriceSettings
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ChatMessageEvent
import xyz.vexo.events.impl.ClientTickEvent
import xyz.vexo.events.impl.HudRenderEvent
import xyz.vexo.events.impl.SackUpdateEvent
import xyz.vexo.events.impl.WorldJoinEvent
import xyz.vexo.features.Module
import xyz.vexo.hud.MoveActiveHudsGui
import xyz.vexo.hud.PreviewSegment
import xyz.vexo.utils.BazaarPrice
import xyz.vexo.utils.CorpseLoot
import xyz.vexo.utils.CorpseType
import xyz.vexo.utils.GemTier
import xyz.vexo.utils.GemstonePrices
import xyz.vexo.utils.Location
import xyz.vexo.utils.LocationUtils
import xyz.vexo.utils.PriceUtils
import xyz.vexo.utils.ShaftGem
import xyz.vexo.utils.chestprofit.ChestProfitEngine
import xyz.vexo.utils.formatCoins
import xyz.vexo.utils.logDebug
import xyz.vexo.utils.modMessage
import xyz.vexo.utils.renderString

/**
 * Profit of the current session and of the current Mineshaft from mining: Gemstones, Glossy Gemstones and Suspicious Scrap from your sack changes,
 * and the Frozen Corpses you opened from their chat message, minus the keys they used up.
 * The session lasts until the game is closed or `/vexo miningprofit reset`, the Mineshaft until you change the world.
 *
 * A corpse's loot goes into the sacks too, and the sack message follows its chat message a few seconds later. What
 * the corpse gave is taken out of the next sack update that has it, however late that comes, so nothing counts
 * twice: gems and scrap are the only loot the sack changes look at. Caged Wisp and Shattered Locket do not go into a sack, and neither do
 * Flawless gems, so nothing is taken out for them.
 */
object MineshaftMiningProfitTracker : Module(
    name = "Mineshaft Mining Profit Tracker",
    description = "Profit of this session and of the current Mineshaft: Gemstones, Glossy Gemstones and Suspicious Scrap from your sack changes, " +
            "and Frozen Corpses from their loot minus keys. Reset with /vexo miningprofit reset",
    toggled = false,
    legacyNames = listOf("Mining Profit Tracker")
) {
    private const val LINE_HEIGHT = 9

    /** The sack message comes up to 5 s after the pickup, possibly after you left the Mineshaft. */
    private const val SACK_GRACE_MS = 15_000L

    /** A corpse's loot message arrives within a moment, later lines are not part of it. */
    private const val LOOT_TIMEOUT_MS = 2_000L

    private const val SCRAP_ID = "SUSPICIOUS_SCRAP"
    private const val GLOSSY_ID = "GLOSSY_GEMSTONE"

    private val DWARVEN_METALS = mapOf(
        "Enchanted Tungsten" to "ENCHANTED_TUNGSTEN",
        "Enchanted Umber" to "ENCHANTED_UMBER",
        "Enchanted Glacite" to "ENCHANTED_GLACITE",
        "Enchanted Mithril" to "ENCHANTED_MITHRIL",
        "Enchanted Titanium" to "ENCHANTED_TITANIUM"
    )

    private val corpseHeaderRegex = Regex("""^(LAPIS|UMBER|TUNGSTEN|VANGUARD) CORPSE LOOT!$""")
    private val sackGemRegex = Regex("""^(?:\S+ )?(Rough|Flawed|Fine) (\w+) Gemstones?$""", RegexOption.IGNORE_CASE)

    /** A reward line is its name, then the amount when it is more than one: "Flawed Peridot Gemstone x100". */
    private val lootLineRegex = Regex("""^(.+?)(?: x([\d,]+))?$""")
    private val lootGemRegex = Regex("""^(Rough|Flawed|Fine|Flawless) (\w+) Gemstone$""")
    private val goblinEggRegex = Regex("""^(Green|Red|Yellow|Blue) Goblin Egg$""")
    private val leadingSymbolRegex = Regex("""^[^A-Za-z]+""")
    private val ignoredLoot = setOf("Glacite Powder")

    /** Loot whose item id does not follow from its name. */
    private val specialLootIds = mapOf("Enchanted Book (Ice Cold I)" to "ENCHANTMENT_ICE_COLD_I")

    private val hud by HudSetting(
        name = "Move HUD",
        description = "Position of the Mineshaft Mining Profit Tracker",
        defaultText = "Mining Profit"
    )

    private val alwaysShow by BooleanSetting(
        "Always Show",
        "Show the HUD outside the Dwarven Mines and Mineshafts too",
        false
    )

    private val showGemstones by BooleanSetting("Gemstones", "Gemstones that came into your sacks", true)
    private val showMetals by BooleanSetting(
        "Dwarven Metals",
        "Enchanted Tungsten, Umber, Glacite, Mithril and Titanium that came into your sacks",
        true
    )
    private val showGlossy by BooleanSetting("Glossy Gemstones", "Glossy Gemstones that came into your sacks", true)
    private val showScrap by BooleanSetting("Scrap", "Suspicious Scrap that came into your sacks", true)
    private val showCorpses by BooleanSetting("Corpses", "Loot of the corpses you opened minus the keys they used", true)
    private val showMineshaft by BooleanSetting(
        "This Mineshaft",
        "Profit of the Mineshaft you are in: Gemstones, Glossy Gemstones, Scrap, Dwarven Metals and Corpses, even those turned off above",
        true
    )
    private val mineshaftSummary by BooleanSetting(
        "Mineshaft Summary",
        "Chat message with the profit of a Mineshaft right after you left it",
        true
    )

    private val priceSettings = PriceSettings(
        npcOnlyOption = true
    )

    private class MiningLoot {
        val gems = HashMap<Pair<ShaftGem, GemTier>, Int>()
        var glossy = 0
        var scrap = 0

        val metals = HashMap<String, Int>()

        val corpseLoot = HashMap<String, Int>()

        val keysUsed = HashMap<String, Int>()
        var corpsesOpened = 0

        fun clear() {
            gems.clear()
            glossy = 0
            scrap = 0
            metals.clear()
            corpseLoot.clear()
            keysUsed.clear()
            corpsesOpened = 0
        }
    }

    private val sessionLoot = MiningLoot()
    private val mineshaftLoot = MiningLoot()
    private var inMineshaft = false

    private val allLoots = listOf(sessionLoot, mineshaftLoot)

    private val pending = HashMap<String, Int>()

    private var lootType: CorpseType? = null
    private var inRewards = false
    private var lootStart = 0L

    private var lastInArea = 0L
    private var tick = 0
    private var lines: List<String> = emptyList()

    private fun inMiningArea() = LocationUtils.isIn(Location.Mineshaft, Location.DwarvenMines)

    /** Starts a new session, and the current Mineshaft over. */
    fun reset() {
        sessionLoot.clear()
        mineshaftLoot.clear()
        pending.clear()
        lootType = null
        lines = buildLines()
        modMessage("§aMining profit session reset.")
    }

    @EventHandler
    fun onWorldJoin(event: WorldJoinEvent) {
        if (inMineshaft && mineshaftSummary) sendSummary()
        inMineshaft = false
        mineshaftLoot.clear()
        lootType = null
    }

    /** Sends the profit of the Mineshaft you just left. */
    private fun sendSummary() {
        val s = snapshot(mineshaftLoot)
        modMessage(
            "§6Last Mineshaft: §f${formatCoins(s.total)} §7(Gemstones §f${formatCoins(s.gemCoins)}§7, " +
                    "Glossy §f${formatCoins(s.glossyCoins)}§7, Scrap §f${formatCoins(s.scrapCoins)}§7, " +
                    "Dwarven Metals §f${formatCoins(s.metalCoins)}§7, " +
                    "Corpses §f${formatCoins(s.corpseCoins)}§7)"
        )
    }

    /**
     * Takes what a corpse gave out of a sack change.
     *
     * @param id Item id of the change.
     * @param amount What came into the sack.
     * @return What is left of [amount] once the corpse's part is out.
     */
    private fun withoutCorpse(id: String, amount: Int): Int {
        val waiting = pending[id] ?: return amount
        val taken = min(waiting, amount)
        if (taken == waiting) pending.remove(id) else pending[id] = waiting - taken
        return amount - taken
    }

    @EventHandler
    fun onSack(event: SackUpdateEvent) {
        val inArea = inMiningArea()
        val counts = inArea || System.currentTimeMillis() - lastInArea <= SACK_GRACE_MS
        val activeLoots = listOfNotNull(sessionLoot.takeIf { counts }, mineshaftLoot.takeIf { LocationUtils.isIn(Location.Mineshaft) })

        for (change in event.changes) {
            val name = change.itemName.trim()
            if (name.endsWith("Glossy Gemstone")) {
                if (change.delta > 0) activeLoots.forEach { it.glossy += change.delta }
                continue
            }
            DWARVEN_METALS[name]?.let { id ->
                if (change.delta > 0) activeLoots.forEach { it.metals.merge(id, change.delta, Int::plus) }
                continue
            }
            if (name.endsWith("Suspicious Scrap")) {
                if (change.delta <= 0) continue
                val rest = withoutCorpse(SCRAP_ID, change.delta)
                activeLoots.forEach { it.scrap += rest }
                continue
            }
            val match = sackGemRegex.matchEntire(name) ?: continue
            val tier = GemTier.entries.firstOrNull { it.displayName.equals(match.groupValues[1], true) } ?: continue
            val gem = ShaftGem.fromName(match.groupValues[2]) ?: continue
            if (change.delta > 0) {
                val rest = withoutCorpse(tier.itemId(gem), change.delta)
                if (rest != 0) activeLoots.forEach { it.gems.merge(gem to tier, rest, Int::plus) }
                continue
            }

            if (inArea && tier != GemTier.FINE) activeLoots.forEach { it.gems.merge(gem to tier, change.delta, Int::plus) }
        }
    }

    @EventHandler
    fun onChat(event: ChatMessageEvent) {
        for (line in event.unformattedMessage.split('\n')) handleLine(line.trim())
    }

    private fun handleLine(line: String) {
        corpseHeaderRegex.matchEntire(line)?.let { header ->
            startCorpse(CorpseType.fromName(header.groupValues[1]) ?: return)
            return
        }

        val type = lootType ?: return
        if (System.currentTimeMillis() - lootStart > LOOT_TIMEOUT_MS) {
            lootType = null
            return
        }
        when {
            line.startsWith("▬") -> lootType = null
            line == "REWARDS" -> inRewards = true
            inRewards -> addLoot(line, type)
        }
    }

    private fun startCorpse(type: CorpseType) {
        lootType = type
        inRewards = false
        lootStart = System.currentTimeMillis()
        val keyId = CorpseLoot.table(type).keyId
        for (loot in allLoots) {
            loot.corpsesOpened++
            if (keyId != null) loot.keysUsed.merge(keyId, 1, Int::plus)
        }
    }

    private fun addLoot(line: String, type: CorpseType) {
        val match = lootLineRegex.matchEntire(line.replace(leadingSymbolRegex, "")) ?: return
        val name = match.groupValues[1].trim()
        val amount = match.groupValues[2].replace(",", "").toIntOrNull() ?: 1
        if (name.isEmpty() || name in ignoredLoot) return

        var goesIntoSack = false
        val gemMatch = lootGemRegex.matchEntire(name)
        val gem = gemMatch?.let { ShaftGem.fromName(it.groupValues[2]) }
        val tier = gemMatch?.let { m -> GemTier.entries.firstOrNull { it.displayName == m.groupValues[1] } }
        val id = if (gem != null && tier != null) {
            goesIntoSack = tier != GemTier.FLAWLESS
            tier.itemId(gem)
        } else {
            goblinEggRegex.matchEntire(name)?.let { "GOBLIN_EGG_${it.groupValues[1].uppercase()}" }
                ?: specialLootIds[name] ?: ChestProfitEngine.lootIdFor(name) ?: return
        }
        if (id == SCRAP_ID) goesIntoSack = true

        allLoots.forEach { it.corpseLoot.merge(id, amount, Int::plus) }
        if (goesIntoSack) {
            pending.merge(id, amount, Int::plus)
        }
        if (GemstonePrices.lootPrice(id, priceSettings.options) <= 0) {
            logDebug("[Mining Profit] No price for ${type.displayName} corpse loot \"$name\" ($id), counted as 0")
        }
    }

    /**
     * Snapshot of a loot evaluated at the current prices.
     *
     * Contains the total value of gemstones, Glossy Gemstones, Suspicious Scrap and corpse loot,
     * with the cost of the keys used to open corpses already deducted from the corpse profit.
     *
     * Also keeps the item counts and key costs needed to display a breakdown in the HUD.
     *
     * @property gemCoins Total value of collected gemstones.
     * @property glossy Number of collected Glossy Gemstones.
     * @property glossyCoins Total value of collected Glossy Gemstones.
     * @property scrap Number of collected Suspicious Scrap.
     * @property scrapCoins Total value of collected Suspicious Scrap.
     * @property metalCoins Total value of collected Dwarven Metals.
     * @property corpsesOpened Number of corpses opened.
     * @property corpseCoins Net profit from corpse loot after deducting key costs.
     * @property keyCoins Total value of keys used to open corpses.
     * @property keyPriceMissing Whether at least one used key has no available price.
     */
    private class Snapshot(
        val gemCoins: Double,
        val glossy: Int,
        val glossyCoins: Double,
        val scrap: Int,
        val scrapCoins: Double,
        val metalCoins: Double,
        val corpsesOpened: Int,
        val corpseCoins: Double,
        val keyCoins: Double,
        val keyPriceMissing: Boolean
    ) {
        val total: Double get() = gemCoins + glossyCoins + scrapCoins + metalCoins + corpseCoins
    }

    /**
     * Fixed values for the HUD preview, so it looks the same for everyone. They follow the real prices: a Glossy
     * Gemstone is worth about 1.2M, a Suspicious Scrap about 120k and an Umber Key about 3.5M.
     */
    private val EXAMPLE = Snapshot(
        gemCoins = 2_400_000.0, glossy = 3, glossyCoins = 3_660_000.0, scrap = 4, scrapCoins = 488_000.0,
        metalCoins = 315_000.0,
        corpsesOpened = 4, corpseCoins = 1_800_000.0, keyCoins = 3_500_000.0, keyPriceMissing = false
    )
    private const val EXAMPLE_MINESHAFT_COINS = 2_100_000.0

    /** Values of [loot] at today's prices. */
    private fun snapshot(loot: MiningLoot): Snapshot {
        val options = priceSettings.options
        val gemCoins = loot.gems.entries.sumOf { (key, amount) -> amount * GemstonePrices.gemPrice(key.first, key.second, options) }

        val keyOptions = options.copy(npc = false, bazaarPrice = BazaarPrice.SELL_OFFER, includeTaxes = false)
        val keyPrices = loot.keysUsed.mapValues { (id, _) -> PriceUtils.getPrice(id, keyOptions).coerceAtLeast(0).toDouble() }
        val keyCoins = loot.keysUsed.entries.sumOf { (id, amount) -> amount * (keyPrices[id] ?: 0.0) }
        val lootCoins = loot.corpseLoot.entries.sumOf { (id, amount) -> amount * GemstonePrices.lootPrice(id, options) }

        return Snapshot(
            gemCoins = gemCoins,
            glossy = loot.glossy,
            glossyCoins = loot.glossy * GemstonePrices.sellPrice(GLOSSY_ID, options),
            scrap = loot.scrap,
            scrapCoins = loot.scrap * GemstonePrices.sellPrice(SCRAP_ID, options),
            metalCoins = loot.metals.entries.sumOf { (id, amount) -> amount * GemstonePrices.sellPrice(id, options) },
            corpsesOpened = loot.corpsesOpened,
            corpseCoins = lootCoins - keyCoins,
            keyCoins = keyCoins,
            keyPriceMissing = keyPrices.values.any { it <= 0 }
        )
    }

    /**
     * @param s The session.
     * @param mineshaftCoins Profit of the current Mineshaft, null outside of one.
     */
    private fun format(s: Snapshot, mineshaftCoins: Double?): List<String> {
        val result = mutableListOf("§b§lMining Profit §7(Session)")
        var total = 0.0
        if (showGemstones) {
            result += "§dGemstones: §f${formatCoins(s.gemCoins)}"
            total += s.gemCoins
        }
        if (showMetals) {
            result += "§3Dwarven Metals: §f${formatCoins(s.metalCoins)}"
            total += s.metalCoins
        }
        if (showGlossy) {
            result += "§6Glossy: §f${s.glossy} §7(${formatCoins(s.glossyCoins)})"
            total += s.glossyCoins
        }
        if (showScrap) {
            result += "§eScrap: §f${s.scrap} §7(${formatCoins(s.scrapCoins)})"
            total += s.scrapCoins
        }
        if (showCorpses) {
            val keys = if (s.keyPriceMissing) "§cno key price" else "keys §c-${formatCoins(s.keyCoins)}"
            result += "§9Corpses: §f${formatCoins(s.corpseCoins)} §7(${s.corpsesOpened} opened, $keys§7)"
            total += s.corpseCoins
        }
        result += "§a§lTotal: §f${formatCoins(total)}"
        if (showMineshaft && mineshaftCoins != null) result += "§6§lThis Mineshaft: §f${formatCoins(mineshaftCoins)}"
        return result
    }

    private fun buildLines(): List<String> = format(
        snapshot(sessionLoot),
        if (LocationUtils.isIn(Location.Mineshaft)) snapshot(mineshaftLoot).total else null
    )

    @EventHandler
    fun onTick(event: ClientTickEvent) {
        if (inMiningArea()) lastInArea = System.currentTimeMillis()
        if (LocationUtils.isIn(Location.Mineshaft)) inMineshaft = true
        if (++tick % 10 != 0) return
        lines = runCatching(::buildLines).getOrDefault(emptyList())
    }

    @EventHandler
    fun onRender(event: HudRenderEvent) {
        val preview = format(EXAMPLE, EXAMPLE_MINESHAFT_COINS)
        hud.text = preview.joinToString("\n")
        hud.preview = preview.mapIndexed { i, text -> PreviewSegment(text, 0, i * LINE_HEIGHT, 0xFFFFFF) }
        if (mc.gui.screen() is MoveActiveHudsGui) return
        if (!alwaysShow && !inMiningArea()) return

        val scale = hud.scale
        lines.forEachIndexed { i, text ->
            renderString(event.context, text, hud.x.toFloat(), hud.y + i * LINE_HEIGHT * scale, scale)
        }
    }
}