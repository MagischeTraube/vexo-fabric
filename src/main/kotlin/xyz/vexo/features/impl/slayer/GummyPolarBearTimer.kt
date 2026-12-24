package xyz.vexo.features.impl.slayer

import xyz.vexo.config.impl.BooleanSetting
import xyz.vexo.config.impl.HudSetting
import xyz.vexo.config.impl.SliderSetting
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ServerTickEvent
import xyz.vexo.features.Module
import xyz.vexo.utils.ConsumableExpiryWatcher
import xyz.vexo.utils.ConsumableExpiryWatcher.Crossing
import xyz.vexo.utils.ConsumableTracker
import xyz.vexo.utils.ConsumableTracker.Consumable
import xyz.vexo.utils.alert
import xyz.vexo.utils.formatDuration

object GummyPolarBearTimer : Module(
    name = "Gummy Polar Bear Timer",
    description = "Shows how long your Re-heated Gummy Polar Bear is still active, every one eaten adds an hour. " +
        "Open /effects to sync the time",
    toggled = false
) {
    private const val SCREEN_TICKS = 40

    private val hud by HudSetting(name = "Move HUD", defaultText = "§bGummy Polar Bear: §a1:59:59")

    private val reminder by SliderSetting(
        "Reminder (min)", "Minutes before the Gummy Polar Bear runs out to remind you. 0 = only at the end",
        0.0, 0.0, 120.0, 1.0
    )
    private val alertOnExpiry by BooleanSetting("Alert on Expiry", "Alert when the Gummy Polar Bear runs out", true)
    private val onScreen by BooleanSetting("Alert On Screen", "Show the alerts on screen, not only in chat", true)
    private val alertHud by HudSetting(name = "Move Alert HUD", defaultText = "§b§lGUMMY POLAR BEAR ENDING")
        .dependsOn { onScreen }

    private val watcher = ConsumableExpiryWatcher()

    override fun onDisable() {
        super.onDisable()
        hud.visible = false
        watcher.reset()
    }

    @EventHandler
    fun onServerTick(event: ServerTickEvent) {
        when (watcher.update(Consumable.GUMMY_POLAR_BEAR, reminder.toLong() * 60)) {
            Crossing.REMINDER -> {
                val left = formatDuration(ConsumableTracker.timer(Consumable.GUMMY_POLAR_BEAR).remainingSeconds)
                alert("§b§lGUMMY POLAR BEAR ENDING", "§eYour §bGummy Polar Bear §eruns out in §f$left§e.",
                    onScreen, alertHud, SCREEN_TICKS)
            }
            Crossing.EXPIRED -> if (alertOnExpiry) {
                alert("§b§lGUMMY POLAR BEAR EXPIRED", "§eYour §bGummy Polar Bear §eran out.", onScreen, alertHud, SCREEN_TICKS)
            }
            null -> {}
        }
        updateHud()
    }

    private fun updateHud() {
        val timer = ConsumableTracker.timer(Consumable.GUMMY_POLAR_BEAR)
        if (timer.unknown) {
            hud.text = "§bGummy Polar Bear: §eUnknown"
            hud.visible = true
            return
        }
        val totalSeconds = timer.remainingSeconds
        if (totalSeconds <= 0) {
            hud.visible = false
            return
        }
        val color = if (totalSeconds <= 60) "§c" else "§a"
        val hours = totalSeconds / 3600
        val time = if (hours > 0) "%d:%02d:%02d".format(hours, totalSeconds % 3600 / 60, totalSeconds % 60)
        else "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
        hud.text = "§bGummy Polar Bear: $color$time"
        hud.visible = true
    }
}
