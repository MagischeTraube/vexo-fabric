package xyz.vexo.utils

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ActionBarEvent
import xyz.vexo.events.impl.ChatMessageEvent
import xyz.vexo.events.impl.PacketReceiveEvent
import xyz.vexo.events.impl.SackUpdateEvent
import xyz.vexo.events.impl.ServerLeaveEvent
import xyz.vexo.events.impl.WorldJoinEvent

enum class CorpseType(val displayName: String) {
    LAPIS("Lapis"),
    UMBER("Umber"),
    TUNGSTEN("Tungsten"),
    VANGUARD("Vanguard");

    companion object {
        fun fromName(name: String): CorpseType? =
            entries.firstOrNull { it.displayName.equals(name, ignoreCase = true) }
    }
}

data class Corpse(val type: CorpseType, val opened: Boolean)

enum class GemQuality(val displayName: String, val roughValue: Long) {
    ROUGH("Rough", 1),
    FLAWED("Flawed", 80),
    FINE("Fine", 80L * 80);

    companion object {
        fun fromName(name: String): GemQuality? =
            entries.firstOrNull { it.displayName.equals(name, ignoreCase = true) }
    }
}

data class GemKey(val quality: GemQuality, val gem: String)

object MineshaftUtils {

    const val REQUIRED_MOB_KILLS = 10
    // Cap: beyond 20 the odds (1 in 209M+) are unreachable in practice
    private const val SCRAP_MAX_EXPONENT = 20

    private val corpseLineRegex = Regex(
        """^(Lapis|Umber|Tungsten|Vanguard): (NOT LOOTED|LOOTED)$""",
        RegexOption.IGNORE_CASE
    )

    private val combatXpRegex = Regex("""\+([\d,]+(?:\.\d+)?) Combat \(([^)]+)\)""")

    private val scrapRegex = Regex("""^EXCAVATOR! You found a Suspicious Scrap!$""")

    private val fortunateFreezingRegex = Regex("""^FORTUNATE FREEZING STARTED!$""")

    private val corpseSlots = ConcurrentHashMap<UUID, Corpse>()

    @Volatile private var lastCombatXp: String? = null

    @Volatile var mineshaftMobKills: Int = 0
        private set

    @Volatile var scrapCount: Int = 0
        private set

    @Volatile var fortunateFreezingActive: Boolean = false
        private set

    val hasEnoughMobKills: Boolean get() = mineshaftMobKills >= REQUIRED_MOB_KILLS

    val corpses: List<Corpse> get() = corpseSlots.values.toList()

    fun corpseCount(type: CorpseType): Int = corpseSlots.values.count { it.type == type }

    fun openedCorpseCount(type: CorpseType): Int =
        corpseSlots.values.count { it.type == type && it.opened }

    fun unopenedCorpseCount(type: CorpseType): Int = corpseCount(type) - openedCorpseCount(type)

    val totalCorpseCount: Int get() = corpseSlots.size
    val totalOpenedCorpseCount: Int get() = corpseSlots.values.count { it.opened }

    /** e.g. "Lapis 1/2, Umber 0/1" (opened/total). */
    fun corpseSummary(): String =
        CorpseType.entries
            .filter { corpseCount(it) > 0 }
            .joinToString(", ") { "${it.displayName} ${openedCorpseCount(it)}/${corpseCount(it)}" }
            .ifEmpty { "No corpses" }

    /**
     * Denominator x of the chance 1/x for the next Suspicious Scrap.
     * Formula: 200 * 2^n, n = scraps already found.
     */
    fun nextScrapChanceDenominator(): Long =
        200L * (1L shl scrapCount.coerceAtMost(SCRAP_MAX_EXPONENT))

    /** Chance for the next Scrap as text, e.g. "1/400". */
    fun nextScrapChance(): String = "1/${"%,d".format(nextScrapChanceDenominator())}"

    fun nextScrapChancePercent(): Double = 100.0 / nextScrapChanceDenominator()

    private val gemstoneNameRegex =
        Regex("""^(?:\S+ )?(Rough|Flawed|Fine) (.+) Gemstones?$""", RegexOption.IGNORE_CASE)

    private val gemstoneMap = ConcurrentHashMap<GemKey, Int>()

    val gemstones: Map<GemKey, Int> get() = gemstoneMap.toMap()

    /**
     * Returns the amount of gemstones of the given quality and gem type.
     * If gem is null, returns the total amount of gemstones of the given quality.
     *
     * @param quality The quality of the gemstones to count.
     * @param gem The specific gem type to count, or null to count all gems of the given quality.
     * @return The total amount of gemstones matching the criteria.
     */
    fun gemstoneAmount(quality: GemQuality, gem: String? = null): Int =
        gemstoneMap.entries
            .filter { it.key.quality == quality && (gem == null || it.key.gem.equals(gem, ignoreCase = true)) }
            .sumOf { it.value }

    /**
     * Returns the total value of all gemstones in the mineshaft, converted to rough value.
     */
    val gemstoneRoughEquivalent: Long
        get() = gemstoneMap.entries.sumOf { it.key.quality.roughValue * it.value }

    fun reset() {
        corpseSlots.clear()
        mineshaftMobKills = 0
        lastCombatXp = null
        scrapCount = 0
        fortunateFreezingActive = false
    }

    @EventHandler
    fun onSackChange(event: SackUpdateEvent) {
        if (!LocationUtils.isIn(Location.Mineshaft)) return

        for (change in event.changes) {
            if (!change.itemName.contains("Gemstone", ignoreCase = true)) continue
            val match = gemstoneNameRegex.matchEntire(change.itemName.trim()) ?: continue
            val quality = GemQuality.fromName(match.groupValues[1]) ?: continue

            if (quality == GemQuality.FINE && change.delta < 0) continue

            gemstoneMap.merge(GemKey(quality, match.groupValues[2]), change.delta, Int::plus)
        }
    }

    @EventHandler
    fun onWorldJoin(event: WorldJoinEvent) = reset()

    @EventHandler
    fun onLeave(event: ServerLeaveEvent) = reset()

    @EventHandler
    fun onChat(event: ChatMessageEvent) {
        if (!LocationUtils.isIn(Location.Mineshaft)) return

        val message = event.unformattedMessage.trim()

        if (scrapRegex.matches(message)) {
            scrapCount++
            return
        }

        if (fortunateFreezingRegex.matches(message)) {
            fortunateFreezingActive = true
        }
    }

    @EventHandler
    fun onActionBar(event: ActionBarEvent) {
        if (!LocationUtils.isIn(Location.Mineshaft)) return

        val message = event.unformattedText.trim()

        val match = combatXpRegex.find(message)?.value ?: return

        if (match == lastCombatXp) return

        lastCombatXp = match
        mineshaftMobKills++
    }

    @EventHandler
    fun onPacket(event: PacketReceiveEvent) {
        val packet = event.packet as? ClientboundPlayerInfoUpdatePacket ?: return
        if (ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME !in packet.actions()) return

        for (entry in packet.entries()) {
            val text = entry.displayName?.string?.trim()
            val corpse = text?.let(::parseCorpseLine)

            if (corpse != null) corpseSlots[entry.profileId] = corpse
            else corpseSlots.remove(entry.profileId)
        }
    }

    private fun parseCorpseLine(line: String): Corpse? {
        val match = corpseLineRegex.matchEntire(line) ?: return null
        val type = CorpseType.fromName(match.groupValues[1]) ?: return null
        return Corpse(type, opened = match.groupValues[2].equals("LOOTED", ignoreCase = true))
    }
}