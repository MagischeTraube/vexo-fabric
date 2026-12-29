package xyz.vexo.features.impl.mining

import xyz.vexo.utils.formatClock
import xyz.vexo.Vexo.mc
import xyz.vexo.config.impl.BooleanSetting
import xyz.vexo.config.impl.HudSetting
import xyz.vexo.config.impl.SliderSetting
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.HudRenderEvent
import xyz.vexo.events.impl.ServerTickEvent
import xyz.vexo.features.Module
import xyz.vexo.hud.MoveActiveHudsGui
import xyz.vexo.hud.PreviewSegment
import xyz.vexo.utils.ConsumableExpiryWatcher
import xyz.vexo.utils.ConsumableExpiryWatcher.Crossing
import xyz.vexo.utils.ConsumableTracker
import xyz.vexo.utils.ConsumableTracker.Consumable
import xyz.vexo.utils.alert
import xyz.vexo.utils.formatDuration
import xyz.vexo.utils.renderString


object MiningConsumableTimer : Module(
    name = "Mining Consumable Timer",
    description = "Shows how long your Fiesta Flask, Powder Pie, Filet O' Fortune and Chilled Pristine Potato are " +
        "still active. Open /effects to sync the time",
    toggled = false
) {
    private const val LINE_HEIGHT = 9

    /** Minimum space in pixels between the longest label and the time column. */
    private const val COLUMN_GAP = 6

    /** One line: [label] on the left, [time] aligned to the right edge. */
    private class Line(val label: String, val time: String)

    private const val SCREEN_TICKS = 40

    private val hud by HudSetting(name = "Move HUD", defaultText = "§2Powder Pie: §a59:59")

    private val showPie by BooleanSetting("Powder Pie", "Track the Powder Pie", true)
    private val pieReminder by SliderSetting(
        "Powder Pie Reminder (min)", "Minutes before the Powder Pie runs out to remind you. 0 = only at the end",
        0.0, 0.0, 59.0, 1.0
    ).dependsOn { showPie }

    private val showFilet by BooleanSetting("Filet O' Fortune", "Track the Filet O' Fortune", true)
    private val filetReminder by SliderSetting(
        "Filet O' Fortune Reminder (min)", "Minutes before the Filet O' Fortune runs out to remind you. 0 = only at the end",
        0.0, 0.0, 59.0, 1.0
    ).dependsOn { showFilet }

    private val showPotato by BooleanSetting("Chilled Pristine Potato", "Track the Chilled Pristine Potato", true)
    private val potatoReminder by SliderSetting(
        "Chilled Pristine Potato Reminder (min)",
        "Minutes before the Chilled Pristine Potato runs out to remind you. 0 = only at the end",
        0.0, 0.0, 59.0, 1.0
    ).dependsOn { showPotato }

    private val showFlask by BooleanSetting("Fiesta Flask", "Track the Fiesta Flask", true)
    private val flaskReminder by SliderSetting(
        "Fiesta Flask Reminder (min)", "Minutes before the Fiesta Flask runs out to remind you. 0 = only at the end",
        0.0, 0.0, 59.0, 1.0
    ).dependsOn { showFlask }

    private val alertOnExpiry by BooleanSetting("Alert on Expiry", "Alert when a tracked consumable runs out", true)
    private val onScreen by BooleanSetting("Alert On Screen", "Show the alerts on screen, not only in chat", true)
    private val alertHud by HudSetting(name = "Move Alert HUD", defaultText = "§6§lFILET O' FORTUNE ENDING")
        .dependsOn { onScreen }

    /**
     * A tracked consumable.
     *
     * @param color Color code of its label.
     * @param preview Time shown on the move screen.
     */
    private class Entry(
        val consumable: Consumable,
        val color: String,
        val preview: String,
        val enabled: () -> Boolean,
        val reminderMinutes: () -> Double
    )

    /** The consumables in the order they are shown. */
    private val ENTRIES = listOf(
        Entry(Consumable.POWDER_PIE, "§2", "§a59:59", { showPie }, { pieReminder }),
        Entry(Consumable.FILET_O_FORTUNE, "§6", "§a10:59", { showFilet }, { filetReminder }),
        Entry(Consumable.CHILLED_PRISTINE_POTATO, "§5", "§c0:59", { showPotato }, { potatoReminder }),
        Entry(Consumable.FIESTA_FLASK, "§d", "§a59:59", { showFlask }, { flaskReminder })
    )

    private val watcher = ConsumableExpiryWatcher()

    private fun previewLines(): List<Line> =
        ENTRIES.filter { it.enabled() }.map { Line("${it.color}${it.consumable.displayName}:", it.preview) }

    private var lines: List<Line> = emptyList()

    override fun onEnable() {
        super.onEnable()
        hud.visible = false
    }

    override fun onDisable() {
        super.onDisable()
        hud.visible = false
        lines = emptyList()
        watcher.reset()
    }

    @EventHandler
    fun onServerTick(event: ServerTickEvent) {
        for (entry in ENTRIES) {
            val crossing = watcher.update(entry.consumable, entry.reminderMinutes().toLong() * 60)
            if (crossing != null && entry.enabled()) sendAlert(entry, crossing)
        }
        lines = ENTRIES.filter { it.enabled() }.mapNotNull { line(it.consumable, it.color) }
    }

    private fun sendAlert(entry: Entry, crossing: Crossing) {
        val name = entry.consumable.displayName
        when (crossing) {
            Crossing.REMINDER -> {
                val left = formatDuration(ConsumableTracker.timer(entry.consumable).remainingSeconds)
                alert("${entry.color}§l${name.uppercase()} ENDING", "§eYour ${entry.color}$name §eruns out in §f$left§e.",
                    onScreen, alertHud, SCREEN_TICKS)
            }
            Crossing.EXPIRED -> if (alertOnExpiry) {
                alert("${entry.color}§l${name.uppercase()} EXPIRED", "§eYour ${entry.color}$name §eran out.",
                    onScreen, alertHud, SCREEN_TICKS)
            }
        }
    }

    private fun line(consumable: Consumable, color: String): Line? {
        val timer = ConsumableTracker.timer(consumable)
        val label = "$color${consumable.displayName}:"
        if (timer.unknown) return Line(label, "§eUnknown")

        val totalSeconds = timer.remainingSeconds
        if (totalSeconds <= 0) return null

        val timeColor = if (totalSeconds <= 60) "§c" else "§a"
        val paused = consumable == Consumable.FIESTA_FLASK && ConsumableTracker.flaskPaused
        val suffix = if (paused) " §7(paused)" else ""
        return Line(label, "$timeColor${formatClock(totalSeconds, showHours = false)}$suffix")
    }

    /**
     * Places the labels at the left edge and every time right-aligned to one column.
     *
     * @return The pieces to draw, at unscaled pixel offsets from the HUD position.
     */
    private fun layout(lines: List<Line>): List<PreviewSegment> {
        val labelWidth = lines.maxOfOrNull { mc.font.width(it.label) } ?: 0
        val timeWidth = lines.maxOfOrNull { mc.font.width(it.time) } ?: 0
        val right = labelWidth + COLUMN_GAP + timeWidth
        return lines.flatMapIndexed { i, line ->
            val y = i * LINE_HEIGHT
            listOf(
                PreviewSegment(line.label, 0, y, 0xFFFFFF),
                PreviewSegment(line.time, right - mc.font.width(line.time), y, 0xFFFFFF)
            )
        }
    }

    @EventHandler
    fun onRender(event: HudRenderEvent) {
        hud.visible = false
        val preview = previewLines()
        hud.text = preview.joinToString("\n") { "${it.label} ${it.time}" }
        hud.preview = layout(preview)
        if (mc.gui.screen() is MoveActiveHudsGui) return

        val scale = hud.scale
        layout(lines).forEach { segment ->
            renderString(event.context, segment.text, hud.x + segment.x * scale, hud.y + segment.y * scale, scale)
        }
    }
}
