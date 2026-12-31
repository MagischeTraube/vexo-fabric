package xyz.vexo.utils

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket
import net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket
import net.minecraft.world.item.ItemStack
import xyz.vexo.Vexo.mc
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ChatMessageEvent
import xyz.vexo.events.impl.GuiRenderEvent
import xyz.vexo.events.impl.ItemUseEvent
import xyz.vexo.events.impl.PacketReceiveEvent
import xyz.vexo.events.impl.ServerTickEvent

/**
 * Tracks consumables with a timed buff: whether they are active and how long they have left.
 *
 * A use is detected by right-clicking the item and the server then shrinking the held stack, the Gummy Polar Bear
 * by its chat message. The time is synced from the tooltip when `/effects` is opened.
 * The Fiesta Flask only counts down while the Mining Fiesta is active, it pauses otherwise; every other one
 * counts down while you are online.
 */
object ConsumableTracker {
    /** One hour in seconds, how long one use of every tracked consumable lasts. */
    private const val HOUR_SECONDS = 60L * 60

    /**
     * @param displayName The item name.
     * @param effectName The name `/effects` lists the buff under.
     */
    enum class Consumable(
        val displayName: String,
        val effectName: String = displayName
    ) {
        FIESTA_FLASK("Fiesta Flask"),
        POWDER_PIE("Powder Pie"),
        FILET_O_FORTUNE("Filet O' Fortune"),
        CHILLED_PRISTINE_POTATO("Chilled Pristine Potato"),
        GUMMY_POLAR_BEAR("Re-heated Gummy Polar Bear", effectName = "Smoldering Polarization");
    }

    class Timer {
        var remainingSeconds = 0L
            internal set

        val isActive: Boolean get() = remainingSeconds > 0
    }

    /** Mining Fortune of the Filet O' Fortune, everywhere. */
    const val FILET_FORTUNE = 20.0

    /** Pristine of the Chilled Pristine Potato, only in Mineshafts. */
    const val POTATO_PRISTINE = 0.1

    private const val EFFECTS_CLEARED = "You cleared all of your active effects!"
    private const val GUMMY_EATEN = "You ate a Re-heated Gummy Polar Bear!"

    private const val CONSUME_WINDOW_MS = 2000L

    private const val MENU_HOTBAR_START = 36

    private val REMAINING = Regex("""^Remaining:\s*(?:(\d+):)?(\d+):(\d+)$""")

    private val timers = Consumable.entries.associateWith { Timer() }

    /** The timer of [consumable]. */
    fun timer(consumable: Consumable): Timer = timers.getValue(consumable)

    /** Whether [consumable] is active on the player. */
    fun isActive(consumable: Consumable): Boolean = timer(consumable).isActive

    /** Whether a Fiesta Flask is active on the player. */
    val isFlaskActive: Boolean get() = isActive(Consumable.FIESTA_FLASK)

    /** Whether the Fiesta Flask countdown is currently halted because there is no Mining Fiesta. */
    val flaskPaused: Boolean get() = !MayorTracker.state.hasFiesta

    /** Epoch second of the last countdown step. */
    private var lastTickSecond = 0L

    /**
     * A right-clicked stack the server may still shrink.
     *
     * @param count Its size as last known from the server.
     */
    private class Watch(val consumable: Consumable, var count: Int, var until: Long)

    private val watches = mutableMapOf<Int, Watch>()

    private var syncedScreen: Any? = null
    private val syncedSeconds = mutableMapOf<Consumable, Long>()

    private fun nowSecond(): Long = System.currentTimeMillis() / 1000

    @EventHandler
    fun onItemUse(event: ItemUseEvent) {
        val name = event.stack.hoverName.string.removeFormatting()
        val consumable = Consumable.entries.firstOrNull { it.displayName == name } ?: return
        if (consumable == Consumable.GUMMY_POLAR_BEAR) return
        val slot = mc.player?.inventory?.selectedSlot ?: return
        val now = System.currentTimeMillis()
        val current = watches[slot]
        if (current != null && current.consumable == consumable && now < current.until) {
            current.until = now + CONSUME_WINDOW_MS
        } else {
            watches[slot] = Watch(consumable, event.stack.count, now + CONSUME_WINDOW_MS)
        }
    }

    @EventHandler
    fun onPacket(event: PacketReceiveEvent) {
        when (val packet = event.packet) {
            is ClientboundContainerSetSlotPacket -> mc.execute {
                if (packet.containerId == 0) onSlotUpdate(packet.slot - MENU_HOTBAR_START, packet.item)
            }

            is ClientboundSetPlayerInventoryPacket -> mc.execute {
                onSlotUpdate(packet.slot(), packet.contents())
            }

            is ClientboundContainerSetContentPacket -> mc.execute {
                if (packet.containerId() != 0) return@execute
                for (slot in watches.keys.toList()) {
                    packet.items().getOrNull(MENU_HOTBAR_START + slot)?.let { onSlotUpdate(slot, it) }
                }
            }
        }
    }

    /**
     * Handles slot updates for consumable items.
     *
     * @param slot The slot number.
     * @param stack The item stack in the slot.
     */
    private fun onSlotUpdate(slot: Int, stack: ItemStack) {
        val current = watches[slot] ?: return
        val replaced = !stack.isEmpty && stack.hoverName.string.removeFormatting() != current.consumable.displayName
        if (replaced || mc.gui.screen() is AbstractContainerScreen<*> || System.currentTimeMillis() >= current.until) {
            watches.remove(slot)
            return
        }

        val count = if (stack.isEmpty) 0 else stack.count
        val used = count < current.count
        current.count = count
        if (!used) return

        timer(current.consumable).remainingSeconds = HOUR_SECONDS
    }

    @EventHandler
    fun onChat(event: ChatMessageEvent) {
        when (event.unformattedMessage) {
            // Every one eaten adds another hour
            GUMMY_EATEN -> timer(Consumable.GUMMY_POLAR_BEAR).remainingSeconds += HOUR_SECONDS
            EFFECTS_CLEARED -> timers.values.forEach { it.remainingSeconds = 0L }
        }
    }

    @EventHandler
    fun onServerTick(event: ServerTickEvent) {
        val now = nowSecond()
        val delta = (now - lastTickSecond).coerceIn(0L, 5L)
        lastTickSecond = now
        if (delta == 0L) return

        for ((consumable, timer) in timers) {
            if (timer.remainingSeconds <= 0) continue
            if (consumable == Consumable.FIESTA_FLASK && flaskPaused) continue
            timer.remainingSeconds = (timer.remainingSeconds - delta).coerceAtLeast(0L)
        }
    }

    @EventHandler
    fun onGuiRender(event: GuiRenderEvent) {
        val screen = event.screen as? AbstractContainerScreen<*> ?: return
        if (screen !== syncedScreen) {
            syncedScreen = screen
            syncedSeconds.clear()
        }

        for (slot in screen.menu.slots) {
            val stack = slot.item
            if (stack.isEmpty) continue
            val name = stack.hoverName.string.removeFormatting()
            val consumable = Consumable.entries.firstOrNull { name.startsWith(it.effectName) } ?: continue

            val lore = stack.get(DataComponents.LORE)?.styledLines().orEmpty()
                .map { it.string.removeFormatting().trim() }
            val match = lore.firstNotNullOfOrNull { REMAINING.matchEntire(it) } ?: continue
            val (hours, minutes, seconds) = match.destructured

            val read = (hours.toLongOrNull() ?: 0L) * 3600 + minutes.toLong() * 60 + seconds.toLong()
            if (syncedSeconds.put(consumable, read) == read) continue

            timer(consumable).remainingSeconds = read
        }
    }
}
