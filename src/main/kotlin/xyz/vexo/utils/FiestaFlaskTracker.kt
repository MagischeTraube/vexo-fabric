package xyz.vexo.utils

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.network.protocol.game.ServerboundUseItemPacket
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import xyz.vexo.Vexo.mc
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ChatMessageEvent
import xyz.vexo.events.impl.GuiRenderEvent
import xyz.vexo.events.impl.PacketSendEvent
import xyz.vexo.events.impl.ServerTickEvent

/**
 * Detects whether a Fiesta Flask is active and how long it has left.
 *
 * The use is detected by right-clicking the flask, the time is synced from the tooltip when `/effects` is opened.
 * The countdown only runs while the Mining Fiesta is active, the flask pauses otherwise.
 */
object FiestaFlaskTracker {
    private const val FLASK_NAME = "Fiesta Flask"
    private const val EFFECTS_CLEARED = "You cleared all of your active effects!"
    private const val ALREADY_ACTIVE = "You already have this effect active!"

    /** A flask lasts 60 minutes of Fiesta time. */
    private const val DURATION_MS = 60L * 60 * 1000

    /** How long after a right-click the servers "already active" reply can still arrive. */
    private const val REPLY_WINDOW_MS = 2000L

    private val REMAINING = Regex("""^Remaining:\s*(?:(\d+):)?(\d+):(\d+)$""")

    var remainingMs = 0L
        private set

    /** True if the flask is active but the remaining time isn't known; opening /effects syncs it. */
    var unknown = false
        private set

    /** Whether a flask is active on the player. */
    val isActive: Boolean get() = unknown || remainingMs > 0

    /** Whether the countdown is currently halted because there is no Mining Fiesta. */
    val paused: Boolean get() = !MayorTracker.state.hasFiesta

    private var lastTickMs = 0L

    /** Until when a right-click may still be answered with [ALREADY_ACTIVE]. */
    private var pendingUntil = 0L

    private var syncedScreen: Any? = null

    private var prevRemainingMs = 0L
    private var prevUnknown = false

    @EventHandler
    fun onPacket(event: PacketSendEvent) {
        val packet = event.packet
        if (packet !is ServerboundUseItemPacket || packet.hand != InteractionHand.MAIN_HAND) return
        onFlaskUsed()
    }

    init {
        UseBlockCallback.EVENT.register { player, level, hand, _ ->
            if (level.isClientSide && player === mc.player && hand == InteractionHand.MAIN_HAND) onFlaskUsed()
            InteractionResult.PASS
        }
    }

    private fun onFlaskUsed() {
        val held = mc.player?.mainHandItem ?: return
        if (held.isEmpty) return
        if (held.hoverName.string.removeFormatting() != FLASK_NAME) return

        val now = System.currentTimeMillis()
        // On a double click keep the state from before the first click
        if (now >= pendingUntil) {
            prevRemainingMs = remainingMs
            prevUnknown = unknown
        }
        remainingMs = DURATION_MS
        unknown = false
        pendingUntil = now + REPLY_WINDOW_MS
    }

    @EventHandler
    fun onChat(event: ChatMessageEvent) {
        if (event.unformattedMessage == EFFECTS_CLEARED) {
            remainingMs = 0L
            unknown = false
            pendingUntil = 0L
            return
        }
        if (event.unformattedMessage != ALREADY_ACTIVE) return
        if (System.currentTimeMillis() >= pendingUntil) return
        pendingUntil = 0L

        remainingMs = prevRemainingMs
        unknown = prevUnknown
        if (!unknown && remainingMs <= 0) unknown = true

        if (unknown) {
            modMessage("§eYour Fiesta Flask is active but its time is unknown. Open §f/effects §eto read it.")
        }
    }

    @EventHandler
    fun onServerTick(event: ServerTickEvent) {
        val now = System.currentTimeMillis()
        val delta = (now - lastTickMs).coerceIn(0L, 5000L)
        lastTickMs = now

        if (!unknown && remainingMs > 0 && !paused) remainingMs = (remainingMs - delta).coerceAtLeast(0L)
    }

    @EventHandler
    fun onGuiRender(event: GuiRenderEvent) {
        val screen = event.screen as? AbstractContainerScreen<*> ?: return
        if (screen === syncedScreen) return

        for (slot in screen.menu.slots) {
            val stack = slot.item
            if (stack.isEmpty || !stack.hoverName.string.removeFormatting().startsWith(FLASK_NAME)) continue

            val lore = stack.get(DataComponents.LORE)?.styledLines().orEmpty()
                .map { it.string.removeFormatting().trim() }
            val match = lore.firstNotNullOfOrNull { REMAINING.matchEntire(it) } ?: continue
            val (hours, minutes, seconds) = match.destructured

            remainingMs = ((hours.toLongOrNull() ?: 0L) * 3600 + minutes.toLong() * 60 + seconds.toLong()) * 1000
            unknown = false
            pendingUntil = 0L
            syncedScreen = screen
            return
        }
    }
}
