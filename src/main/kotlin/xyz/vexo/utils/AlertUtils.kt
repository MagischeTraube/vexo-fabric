package xyz.vexo.utils

import xyz.vexo.hud.HudElement

/**
 * Shows an alert of the alert modules.
 *
 * @param screenText Text shown on screen.
 * @param message Chat message.
 * @param onScreen Whether to show [screenText] on screen.
 * @param hud HUD element the text is shown in.
 * @param ticks How long the text stays on screen, in server ticks.
 */
internal fun alert(screenText: String, message: String, onScreen: Boolean, hud: HudElement, ticks: Int) {
    modMessage(message)
    if (onScreen) {
        hud.text = screenText
        hud.showForXServerTicks(ticks)
    }
}
