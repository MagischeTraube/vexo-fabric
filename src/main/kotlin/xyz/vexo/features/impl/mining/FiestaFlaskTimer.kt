package xyz.vexo.features.impl.mining

import xyz.vexo.config.impl.HudSetting
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ServerTickEvent
import xyz.vexo.features.Module
import xyz.vexo.utils.FiestaFlaskTracker

object FiestaFlaskTimer : Module(
    name = "Fiesta Flask Timer",
    description = "Shows how long your Fiesta Flask is still active. Open /effects to sync the time",
    toggled = false
) {
    private val hud by HudSetting(name = "Move HUD", defaultText = "§dFiesta Flask: §a59:59")

    override fun onDisable() {
        super.onDisable()
        hud.visible = false
    }

    @EventHandler
    fun onServerTick(event: ServerTickEvent) {
        if (FiestaFlaskTracker.unknown) {
            hud.text = "§dFiesta Flask: §eUnknown"
            hud.visible = true
            return
        }
        val totalSeconds = (FiestaFlaskTracker.remainingMs + 999) / 1000
        if (totalSeconds <= 0) {
            hud.visible = false
            return
        }
        val color = if (totalSeconds <= 60) "§c" else "§a"
        val suffix = if (FiestaFlaskTracker.paused) " §7(paused)" else ""
        hud.text = "§dFiesta Flask: $color%d:%02d$suffix".format(totalSeconds / 60, totalSeconds % 60)
        hud.visible = true
    }
}
