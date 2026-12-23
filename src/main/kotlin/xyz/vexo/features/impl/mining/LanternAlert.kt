package xyz.vexo.features.impl.mining

import xyz.vexo.config.impl.BooleanSetting
import xyz.vexo.config.impl.HudSetting
import xyz.vexo.config.impl.SliderSetting
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.MineshaftDetectedEvent
import xyz.vexo.events.impl.ServerTickEvent
import xyz.vexo.events.impl.WorldJoinEvent
import xyz.vexo.features.Module
import xyz.vexo.utils.LanternTracker
import xyz.vexo.utils.Location
import xyz.vexo.utils.LocationUtils
import xyz.vexo.utils.alert

object LanternAlert : Module(
    name = "Lantern Alert",
    description = "Warns before your lantern runs out and reminds you to place one in a Mineshaft",
    toggled = false
) {
    private const val PLACE_TEXT = "§6§lPLACE A LANTERN"
    private const val ENDING_TEXT = "§6§lLANTERN ENDING"
    private const val SCREEN_TICKS = 40

    private val warnBefore by SliderSetting(
        "Warn Before End (s)",
        "Seconds before the active lantern runs out to warn you. 0 = off",
        20.0, 0.0, 120.0, 1.0
    )
    private val delay by SliderSetting(
        "Remind After (s)",
        "Seconds without an active lantern before the reminder: after entering a Mineshaft or after the lantern ran out",
        20.0, 0.0, 300.0, 1.0
    )
    private val onScreen by BooleanSetting("On Screen", "Show the alerts on screen", true)
    private val hud by HudSetting(name = "Move HUD", defaultText = PLACE_TEXT).dependsOn { onScreen }

    private var noLanternSince = 0L
    private var reminded = false
    private var warnedEnding = false
    private var hadLantern = false

    private fun reset() {
        noLanternSince = 0L
        reminded = false
        warnedEnding = false
        hadLantern = false
    }

    @EventHandler
    fun onMineshaft(event: MineshaftDetectedEvent) = reset()

    @EventHandler
    fun onWorldJoin(event: WorldJoinEvent) = reset()

    @EventHandler
    fun onServerTick(event: ServerTickEvent) {
        if (!LocationUtils.isIn(Location.Mineshaft)) return
        if (LanternTracker.isActive) onLanternActive() else onNoLantern()
    }

    /** Warns once per lantern when it is about to run out, and arms the reminder for when it has. */
    private fun onLanternActive() {
        noLanternSince = 0L
        reminded = false
        hadLantern = true

        val secondsLeft = LanternTracker.remaining.inWholeSeconds
        if (secondsLeft > warnBefore) {
            warnedEnding = false
            return
        }
        if (warnBefore <= 0 || warnedEnding) return
        warnedEnding = true
        alert(ENDING_TEXT, "§eYour lantern runs out in §f${secondsLeft}s§e.", onScreen, hud, SCREEN_TICKS)
    }

    /** Reminds once after [delay] seconds without an active lantern. */
    private fun onNoLantern() {
        if (reminded) return
        val now = System.currentTimeMillis()
        if (noLanternSince == 0L) noLanternSince = now
        if (now - noLanternSince < delay * 1000) return

        reminded = true
        val message = if (hadLantern) "§eYour lantern ran out." else "§eYou have no lantern placed in this Mineshaft."
        alert(PLACE_TEXT, message, onScreen, hud, SCREEN_TICKS)
    }
}