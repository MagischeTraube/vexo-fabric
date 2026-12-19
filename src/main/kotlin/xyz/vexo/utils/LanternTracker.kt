package xyz.vexo.utils

import net.minecraft.world.entity.decoration.ArmorStand
import xyz.vexo.Vexo
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ClientTickEvent
import xyz.vexo.events.impl.ServerLeaveEvent
import xyz.vexo.events.impl.WorldJoinEvent
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Represents a lantern that can be tracked in the game.
 *
 * @param standName name of the armor stand without the timer, e.g. "Glacite Lantern" for "Glacite Lantern 298s"
 * @param displayName colored name for HUDs
 * @param fullShaft true if the lantern buffs the whole mineshaft (infinite range there)
 * @param speed Mining Speed it gives
 * @param fortune Mining Fortune it gives
 * @param spread Gemstone Spread it gives
 * @param coldResistance Cold Resistance it gives
 */
enum class Lantern(
    val standName: String,
    val displayName: String,
    val fullShaft: Boolean = false,
    val speed: Double = 0.0,
    val fortune: Double = 0.0,
    val spread: Double = 0.0,
    val coldResistance: Double = 0.0
) {
    GOLEMHEART("Golemheart Lantern", "§fGolemheart Lantern", speed = 20.0),
    MITHRIL("Mithril Lantern", "§aMithril Lantern", speed = 40.0, fortune = 10.0),
    TITANIUM("Titanium Lantern", "§9Titanium Lantern", speed = 60.0, fortune = 15.0),
    GLACITE("Glacite Lantern", "§5Glacite Lantern", fullShaft = true, speed = 80.0, fortune = 20.0, coldResistance = 5.0),
    WILL_O_WISP("Will-o'-wisp", "§6§lWill-o'-wisp", fullShaft = true, speed = 100.0, fortune = 25.0, spread = 2.5, coldResistance = 10.0);

    companion object {
        fun fromStandName(name: String): Lantern? = entries.firstOrNull { it.standName == name }
    }
}

object LanternTracker {

    private const val RANGE = 30.0
    private const val SCAN_INTERVAL_TICKS = 10
    private const val MINESHAFT_SCAN_INTERVAL_TICKS = 40 // 2 seconds

    // e.g. "Glacite Lantern 298s" / "Will-o'-wisp 120s"
    private val lanternRegex = Regex(
        "^(" + Lantern.entries.joinToString("|") { Regex.escape(it.standName) } + ") (\\d+)s$"
    )

    private var expiry = 0L
    private var entity: ArmorStand? = null
    private var tick = 0

    /** The currently tracked lantern, or null. Use [isActive] to check if it still counts. */
    var active: Lantern? = null
        private set

    /** Remaining time of the active lantern, or Duration.ZERO. */
    val remaining: Duration
        get() = if (isActive) (expiry - System.currentTimeMillis()).milliseconds else Duration.ZERO

    /**
     * Whether the active lantern is still valid (not expired, not removed, in range).
     * Mineshaft is a special case: full shaft lanterns are active anywhere in the mineshaft.
     */
    val isActive: Boolean
        get() {
            val lantern = active ?: return false
            if (System.currentTimeMillis() >= expiry) return false
            if (lantern.fullShaft && LocationUtils.isIn(Location.Mineshaft)) return true
            val stand = entity ?: return false
            val player = Vexo.mc.player ?: return false
            return stand.isAlive && !stand.isRemoved && stand.distanceTo(player) < RANGE
        }

    @EventHandler
    fun onTick(event: ClientTickEvent) {
        val slow = LocationUtils.isIn(Location.Mineshaft) && isActive
        val interval = if (slow) MINESHAFT_SCAN_INTERVAL_TICKS else SCAN_INTERVAL_TICKS
        if (++tick < interval) return
        tick = 0
        scan()
    }

    private fun scan() {
        val level = Vexo.mc.level ?: return
        val player = Vexo.mc.player ?: return
        val inMineshaft = LocationUtils.isIn(Location.Mineshaft)

        var bestLantern: Lantern? = null
        var bestStand: ArmorStand? = null
        var bestExpiry = 0L

        for (e in level.entitiesForRendering()) {
            if (e !is ArmorStand) continue
            val name = e.customName?.string?.removeFormatting() ?: continue
            val match = lanternRegex.matchEntire(name.trim()) ?: continue
            val lantern = Lantern.fromStandName(match.groupValues[1]) ?: continue

            val inRange = e.distanceTo(player) < RANGE || (inMineshaft && lantern.fullShaft)
            if (!inRange) continue

            val time = System.currentTimeMillis() + match.groupValues[2].toLong() * 1000
            val current = bestLantern
            val better = when {
                current == null -> true
                lantern.ordinal != current.ordinal -> lantern.ordinal > current.ordinal
                else -> time > bestExpiry
            }
            if (better) {
                bestLantern = lantern
                bestStand = e
                bestExpiry = time
            }
        }

        if (bestLantern != null) {
            val currentActive = active
            if (currentActive != null && isActive) {
                if (bestLantern.ordinal < currentActive.ordinal) return
                if (bestLantern.ordinal == currentActive.ordinal && bestExpiry <= expiry) return
            }

            active = bestLantern
            entity = bestStand
            expiry = bestExpiry
        }
    }

    fun reset() {
        active = null
        entity = null
        expiry = 0L
    }

    @EventHandler
    fun onWorldJoin(event: WorldJoinEvent) = reset()
}
