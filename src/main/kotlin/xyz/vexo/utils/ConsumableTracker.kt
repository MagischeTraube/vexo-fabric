package xyz.vexo.utils

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.core.component.DataComponents
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ChatMessageEvent
import xyz.vexo.events.impl.GuiRenderEvent
import xyz.vexo.events.impl.ItemUseEvent
import xyz.vexo.events.impl.ServerTickEvent

/**
 * Tracks consumables with a timed buff: whether they are active and how long they have left.
 *
 * A use is detected by right-clicking the item, the time is synced from the tooltip when `/effects` is opened.
 * The Fiesta Flask only counts down while the Mining Fiesta is active, it pauses otherwise; every other one
 * counts down while you are online.
 */
object ConsumableTracker {
    /** One hour in seconds, how long one use of every tracked consumable lasts. */
    private const val HOUR_SECONDS = 60L * 60

    /**
     * @param displayName The item name, also used to find it in `/effects`.
     * @param stacking Whether every use adds [HOUR_SECONDS] instead of resetting the time to it.
     */
    enum class Consumable(val displayName: String, val stacking: Boolean = false) {
        FIESTA_FLASK("Fiesta Flask"),
        POWDER_PIE("Powder Pie"),
        FILET_O_FORTUNE("Filet O' Fortune"),
        CHILLED_PRISTINE_POTATO("Chilled Pristine Potato"),
        GUMMY_POLAR_BEAR("Re-heated Gummy Polar Bear", stacking = true);
    }

    class Timer {
        var remainingSeconds = 0L
            internal set

        var unknown = false
            internal set

        val isActive: Boolean get() = unknown || remainingSeconds > 0
    }

    /** Mining Fortune of the Filet O' Fortune, everywhere. */
    const val FILET_FORTUNE = 20.0

    /** Pristine of the Chilled Pristine Potato, only in Mineshafts. */
    const val POTATO_PRISTINE = 0.1

    private const val EFFECTS_CLEARED = "You cleared all of your active effects!"
    private const val ALREADY_ACTIVE = "You already have this effect active!"

    /** How long after a right-click the servers "already active" reply can still arrive. */
    private const val REPLY_WINDOW_MS = 2000L

    private val REMAINING = Regex("""^Remaining:\s*(?:(\d+):)?(\d+):(\d+)$""")

    private val timers = Consumable.entries.associateWith { Timer() }

    /** The timer of [consumable]. */
    fun timer(consumable: Consumable): Timer = timers.getValue(consumable)

    /** Whether [consumable] is active on the player. */
    fun isActive(consumable: Consumable): Boolean = timer(consumable).isActive

    private val flask get() = timer(Consumable.FIESTA_FLASK)

    /** Whether a Fiesta Flask is active on the player. */
    val isFlaskActive: Boolean get() = flask.isActive

    /** Whether the Fiesta Flask countdown is currently halted because there is no Mining Fiesta. */
    val flaskPaused: Boolean get() = !MayorTracker.state.hasFiesta

    /** Epoch second of the last countdown step. */
    private var lastTickSecond = 0L

    /** Until when a flask right-click may still be answered with [ALREADY_ACTIVE]. */
    private var pendingUntil = 0L

    private var syncedScreen: Any? = null

    /** Flask state from before the click, restored if the server says the flask was already active. */
    private var prevRemainingSeconds = 0L
    private var prevUnknown = false
    private var prevEndSecond: Long? = null

    private fun nowSecond(): Long = System.currentTimeMillis() / 1000

    @EventHandler
    fun onItemUse(event: ItemUseEvent) {
        val name = event.stack.hoverName.string.removeFormatting()
        val consumable = Consumable.entries.firstOrNull { it.displayName == name } ?: return
        if (consumable == Consumable.FIESTA_FLASK) return onFlaskUse()

        val timer = timer(consumable)
        if (consumable.stacking) {
            timer.remainingSeconds += HOUR_SECONDS
        } else {
            timer.remainingSeconds = HOUR_SECONDS
            timer.unknown = false
        }
    }

    private fun onFlaskUse() {
        val now = System.currentTimeMillis()
        // On a double click keep the state from before the first click
        if (now >= pendingUntil) {
            prevRemainingSeconds = flask.remainingSeconds
            prevUnknown = flask.unknown
            prevEndSecond = if (flaskPaused) null else nowSecond() + flask.remainingSeconds
        }
        flask.remainingSeconds = HOUR_SECONDS
        flask.unknown = false
        pendingUntil = now + REPLY_WINDOW_MS
    }

    @EventHandler
    fun onChat(event: ChatMessageEvent) {
        if (event.unformattedMessage == EFFECTS_CLEARED) {
            timers.values.forEach {
                it.remainingSeconds = 0L
                it.unknown = false
            }
            pendingUntil = 0L
            return
        }
        if (event.unformattedMessage != ALREADY_ACTIVE) return
        if (System.currentTimeMillis() >= pendingUntil) return
        pendingUntil = 0L

        flask.remainingSeconds = prevEndSecond?.let { (it - nowSecond()).coerceAtLeast(0L) } ?: prevRemainingSeconds
        flask.unknown = prevUnknown
        if (!flask.unknown && flask.remainingSeconds <= 0) flask.unknown = true

        if (flask.unknown) {
            modMessage("§eYour Fiesta Flask is active but its time is unknown. Open §f/effects §eto read it.")
        }
    }

    @EventHandler
    fun onServerTick(event: ServerTickEvent) {
        val now = nowSecond()
        val delta = (now - lastTickSecond).coerceIn(0L, 5L)
        lastTickSecond = now
        if (delta == 0L) return

        for ((consumable, timer) in timers) {
            if (timer.unknown || timer.remainingSeconds <= 0) continue
            if (consumable == Consumable.FIESTA_FLASK && flaskPaused) continue
            timer.remainingSeconds = (timer.remainingSeconds - delta).coerceAtLeast(0L)
        }
    }

    @EventHandler
    fun onGuiRender(event: GuiRenderEvent) {
        val screen = event.screen as? AbstractContainerScreen<*> ?: return
        if (screen === syncedScreen) return

        var synced = false
        for (slot in screen.menu.slots) {
            val stack = slot.item
            if (stack.isEmpty) continue
            val name = stack.hoverName.string.removeFormatting()
            val consumable = Consumable.entries.firstOrNull { name.startsWith(it.displayName) } ?: continue

            val lore = stack.get(DataComponents.LORE)?.styledLines().orEmpty()
                .map { it.string.removeFormatting().trim() }
            val match = lore.firstNotNullOfOrNull { REMAINING.matchEntire(it) } ?: continue
            val (hours, minutes, seconds) = match.destructured

            val timer = timer(consumable)
            timer.remainingSeconds = (hours.toLongOrNull() ?: 0L) * 3600 + minutes.toLong() * 60 + seconds.toLong()
            timer.unknown = false
            if (consumable == Consumable.FIESTA_FLASK) pendingUntil = 0L
            synced = true
        }
        if (synced) syncedScreen = screen
    }
}
