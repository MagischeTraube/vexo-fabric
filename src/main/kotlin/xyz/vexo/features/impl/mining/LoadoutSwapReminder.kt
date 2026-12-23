package xyz.vexo.features.impl.mining

import xyz.vexo.config.impl.BooleanSetting
import xyz.vexo.config.impl.HudSetting
import xyz.vexo.config.impl.SelectorOption
import xyz.vexo.config.impl.SelectorSetting
import xyz.vexo.config.impl.SliderSetting
import xyz.vexo.config.impl.StringSetting
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ChatMessageEvent
import xyz.vexo.events.impl.MineshaftDetectedEvent
import xyz.vexo.events.impl.ServerLeaveEvent
import xyz.vexo.events.impl.ServerTickEvent
import xyz.vexo.events.impl.WorldJoinEvent
import xyz.vexo.features.Module
import xyz.vexo.utils.Location
import xyz.vexo.utils.LocationUtils
import xyz.vexo.utils.alert

object LoadoutSwapReminder : Module(
    name = "Loadout Swap Reminder",
    description = "Reminds you to swap to your Mineshaft loadout after entering a Mineshaft and back to your " +
            "spawning loadout after leaving it, unless you already did",
    toggled = false
) {
    private const val SCREEN_TICKS = 60

    /** Sent on every swap, e.g. "You equipped Loadout 5!" or "You equipped Spawning!". */
    private val equippedRegex = Regex("^You equipped (.+)!$")

    private enum class DetectionMode(override val displayName: String) : SelectorOption {
        AUTO("Auto Detect"),
        CUSTOM("Custom")
    }

    private val detection by SelectorSetting(
        "Swap Detection",
        "Auto Detect: any \"You equipped ...\" message after entering/leaving the Mineshaft counts as a swap. " +
                "Custom: enter the names of both loadouts",
        DetectionMode.AUTO
    )

    val spawningLoadout by StringSetting(
        "Spawning Loadout Name",
        "Name of the loadout you spawn Mineshafts with, as in \"You equipped Loadout <name>!\"",
        "Spawning"
    ).apply { dependsOn { detection == DetectionMode.CUSTOM } }

    val miningLoadout by StringSetting(
        "Mineshaft Loadout Name",
        "Name of the loadout you mine Mineshafts with, as in \"You equipped Loadout <name>!\"",
        "Mineshaft Mining"
    ).apply { dependsOn { detection == DetectionMode.CUSTOM } }

    private val onEnter by BooleanSetting("On Entering", "Remind to swap to the Mineshaft loadout in a Mineshaft", true)

    private val enterDelay by SliderSetting(
        "Remind After Entering (s)",
        "Seconds after entering a Mineshaft before the reminder. 0 = right away",
        20.0, 0.0, 60.0, 1.0
    ).apply { dependsOn { onEnter } }

    private val onLeave by BooleanSetting("On Leaving", "Remind to swap back to the spawning loadout after a Mineshaft", true)

    private val leaveDelay by SliderSetting(
        "Remind After Leaving (s)",
        "Seconds after leaving a Mineshaft before the reminder. 0 = right away",
        20.0, 0.0, 60.0, 1.0
    ).apply { dependsOn { onLeave } }

    private val onScreen by BooleanSetting("On Screen", "Show the reminders on screen", true)

    private val hud by HudSetting(name = "Move HUD", defaultText = "§b§lSWAP LOADOUT")

    /** Name of the equipped loadout, null until the first swap was seen. */
    private var equipped: String? = null
    private var wasInShaft = false
    private var enterDueAt = 0L
    private var leaveDueAt = 0L

    private fun reset() {
        equipped = null
        wasInShaft = false
        enterDueAt = 0L
        leaveDueAt = 0L
    }

    /**
     * Whether [name] is the equipped loadout.
     *
     * @param name the name or number of the loadout to check
     * @return true if the loadout is equipped, false otherwise
     */
    private fun isEquipped(name: String): Boolean =
        equipped.equals(name.trim(), ignoreCase = true)

    /**
     * Whether the swap the reminder asks for already happened.
     * Auto: any swap since the last mark. Custom: the given loadout is equipped.
     */
    private fun alreadySwapped(customName: String): Boolean =
        if (detection == DetectionMode.AUTO) equipped != null else isEquipped(customName)

    private fun markSwapPoint() {
        if (detection == DetectionMode.AUTO) equipped = null
    }

    override fun onDisable() {
        super.onDisable()
        reset()
    }

    @EventHandler
    fun onChat(event: ChatMessageEvent) {
        val match = equippedRegex.matchEntire(event.unformattedMessage.trim()) ?: return
        equipped = match.groupValues[1].trim()
    }

    @EventHandler
    fun onMineshaft(event: MineshaftDetectedEvent) {
        wasInShaft = true
        markSwapPoint()
        leaveDueAt = 0L
        enterDueAt = if (onEnter) System.currentTimeMillis() + (enterDelay * 1000).toLong() else 0L
    }

    @EventHandler
    fun onWorldJoin(event: WorldJoinEvent) {
        enterDueAt = 0L
    }

    @EventHandler
    fun onServerLeave(event: ServerLeaveEvent) = reset()

    @EventHandler
    fun onServerTick(event: ServerTickEvent) {
        if (!LocationUtils.isLocationKnown) return
        val now = System.currentTimeMillis()
        val auto = detection == DetectionMode.AUTO

        if (LocationUtils.isIn(Location.Mineshaft)) {
            if (enterDueAt != 0L && now >= enterDueAt) {
                enterDueAt = 0L
                val name = miningLoadout
                if (alreadySwapped(name)) return
                if (auto) alert("§b§lSWAP TO Mineshaft Mining", "§eSwap to your Mineshaft loadout", onScreen, hud, SCREEN_TICKS)
                else alert("§b§lSWAP TO $name", "§eSwap to your Mineshaft loadout: §f$name", onScreen, hud, SCREEN_TICKS)
            }
            return
        }

        if (wasInShaft) {
            wasInShaft = false
            enterDueAt = 0L
            markSwapPoint()
            leaveDueAt = if (onLeave) now + (leaveDelay * 1000).toLong() else 0L
        }
        if (leaveDueAt != 0L && now >= leaveDueAt) {
            leaveDueAt = 0L
            val name = spawningLoadout
            if (alreadySwapped(name)) return
            if (auto) alert("§b§lSWAP TO Mineshaft Spawning", "§eSwap back to your spawning loadout", onScreen, hud, SCREEN_TICKS)
            else alert("§b§lSWAP TO $name", "§eSwap back to your spawning loadout: §f$name", onScreen, hud, SCREEN_TICKS)
        }
    }
}