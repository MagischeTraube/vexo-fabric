package xyz.vexo.utils

import java.util.UUID
import kotlin.math.log2
import java.util.concurrent.ConcurrentHashMap
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ActionBarEvent
import xyz.vexo.events.impl.ChatMessageEvent
import xyz.vexo.events.impl.PacketReceiveEvent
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

object MineshaftUtils {

    const val REQUIRED_MOB_KILLS = 10
    // Cap: beyond 20 the odds (1 in 209M+) are unreachable in practice
    private const val SCRAP_MAX_EXPONENT = 20
    private const val SCRAP_CURVE_FACTOR = 0.8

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

    /** Base Suspicious Scrap chance per block is 1/200; it halves with every scrap found in the shaft. */
    const val BASE_SCRAP_DENOMINATOR = 200L

    /**
     * Denominator x of the chance 1/x for the next Suspicious Scrap.
     * Formula: 200 * 2^n, n = scraps already found.
     */
    fun nextScrapChanceDenominator(): Long =
        BASE_SCRAP_DENOMINATOR * (1L shl scrapCount.coerceAtMost(SCRAP_MAX_EXPONENT))

    /**
     * Scrap chance multiplier: No Stone Unturned (+0.5% per level), Paleontologist (+2.5% per level),
     * Scrappy shard (+1% per level).
     */
    fun scrapChanceMultiplier(noStoneUnturned: Int, paleontologist: Int, scrappy: Int): Double =
        (1 + noStoneUnturned * 0.005) * (1 + paleontologist * 0.025) * (1 + scrappy * 0.01)

    /**
     * Expected Suspicious Scraps in a shaft after mining [blocks].
     */
    fun expectedScraps(blocks: Double, multiplier: Double): Double =
        log2(1 + multiplier / BASE_SCRAP_DENOMINATOR * blocks * SCRAP_CURVE_FACTOR)

    fun reset() {
        corpseSlots.clear()
        mineshaftMobKills = 0
        lastCombatXp = null
        scrapCount = 0
        fortunateFreezingActive = false
    }

    @EventHandler
    fun onWorldJoin(event: WorldJoinEvent) = reset()

    @EventHandler
    fun onLeave(event: ServerLeaveEvent) = reset()

    @EventHandler
    fun onChat(event: ChatMessageEvent) {
        val message = event.unformattedMessage.trim()

        if (fortunateFreezingRegex.matches(message)) {
            fortunateFreezingActive = true
            return
        }

        if (!LocationUtils.isIn(Location.Mineshaft)) return

        if (scrapRegex.matches(message)) scrapCount++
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