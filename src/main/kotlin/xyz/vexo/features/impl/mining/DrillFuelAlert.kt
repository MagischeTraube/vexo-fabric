package xyz.vexo.features.impl.mining

import xyz.vexo.config.impl.BooleanSetting
import xyz.vexo.config.impl.HudSetting
import xyz.vexo.config.impl.SliderSetting
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ActionBarEvent
import xyz.vexo.events.impl.MineshaftDetectedEvent
import xyz.vexo.events.impl.WorldJoinEvent
import xyz.vexo.features.Module
import xyz.vexo.utils.MiningUtils
import xyz.vexo.utils.alert

object DrillFuelAlert : Module(
    name = "Drill Fuel Alert",
    description = "Warns you after leaving a Mineshaft if your drill fuel is low",
    toggled = false
) {
    private const val TEXT = "§c§lREFUEL YOUR DRILL"
    private const val SCREEN_TICKS = 60

    private val threshold by SliderSetting(
        "Fuel Threshold",
        "Warn if the drill has less fuel than this when you leave a Mineshaft",
        default = 5_000.0,
        min = 0.0,
        max = 100_000.0,
        increment = 1000.0

    )
    private val onScreen by BooleanSetting("On Screen", "Show the warning on screen", true)
    private val hud by HudSetting(name = "Move HUD", defaultText = TEXT).dependsOn { onScreen }

    private var inShaft = false

    private var fuelInShaft: Int? = null
    private var fuelMaxInShaft = 0

    @EventHandler
    fun onMineshaft(event: MineshaftDetectedEvent) {
        inShaft = true
        fuelInShaft = null
    }

    @EventHandler
    fun onActionBar(event: ActionBarEvent) {
        if (!inShaft) return
        val (fuel, max) = MiningUtils.parseDrillFuel(event.unformattedText) ?: return
        fuelInShaft = fuel
        fuelMaxInShaft = max
    }

    @EventHandler
    fun onWorldJoin(event: WorldJoinEvent) {
        if (!inShaft) return
        inShaft = false
        val fuel = fuelInShaft ?: return
        fuelInShaft = null
        if (fuel >= threshold) return

        alert(TEXT, "§cDrill fuel low: §f$fuel§7/$fuelMaxInShaft§c. Refuel before the next Mineshaft.", onScreen, hud, SCREEN_TICKS)
    }
}
