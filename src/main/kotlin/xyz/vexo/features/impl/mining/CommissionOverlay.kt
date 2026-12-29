package xyz.vexo.features.impl.mining

import java.util.Locale
import xyz.vexo.Vexo.mc
import xyz.vexo.config.impl.BooleanSetting
import xyz.vexo.config.impl.HudSetting
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.HudRenderEvent
import xyz.vexo.features.Module
import xyz.vexo.hud.MoveActiveHudsGui
import xyz.vexo.hud.PreviewSegment
import xyz.vexo.utils.Commission
import xyz.vexo.utils.CommissionUtils
import xyz.vexo.utils.Location
import xyz.vexo.utils.LocationUtils
import xyz.vexo.utils.renderString

object CommissionOverlay : Module(
    name = "Commission Overlay",
    description = "Shows your active commissions and their progress. Needs the Commissions widget in the tab list (/tablist)"
) {
    private const val LINE_HEIGHT = 9
    private const val TITLE = "§3§lCommissions"

    private val previewCommissions = listOf(
        Commission("Upper Mines Titanium", 40.0),
        Commission("Mithril Miner", 72.5),
        Commission("Goblin Slayer", 100.0)
    )

    private val hud by HudSetting(name = "Move HUD", defaultText = TITLE)
    private val showTitle by BooleanSetting("Show Title", "Show a title above the commissions", true)
    private val hideDone by BooleanSetting("Hide Completed", "Hide commissions that are ready to claim", false)

    @EventHandler
    fun onRender(event: HudRenderEvent) {
        val preview = commissionLines(previewCommissions)
        hud.visible = false
        hud.text = preview.joinToString("\n")
        hud.preview = preview.mapIndexed { i, text -> PreviewSegment(text, 0, i * LINE_HEIGHT, 0xFFFFFF) }
        if (mc.gui.screen() is MoveActiveHudsGui) return

        currentLines().forEachIndexed { i, text ->
            renderString(event.context, text, hud.x.toFloat(), hud.y + i * LINE_HEIGHT * hud.scale, hud.scale)
        }
    }

    private fun currentLines(): List<String> = when {
        CommissionUtils.isWidgetShown -> commissionLines(CommissionUtils.commissions)
        LocationUtils.isIn(Location.DwarvenMines) -> listOf(TITLE, "§cEnable the Commissions widget in /tablist")
        else -> emptyList()
    }

    private fun commissionLines(commissions: List<Commission>): List<String> {
        val shown = commissions.filterNot { hideDone && it.isDone }
        if (shown.isEmpty()) return emptyList()
        return (if (showTitle) listOf(TITLE) else emptyList()) + shown.map { "§f${it.name}: ${progressText(it)}" }
    }

    private fun progressText(commission: Commission): String = when {
        commission.isDone -> "§a§lDONE"
        commission.percent >= 50 -> "§e${formatPercent(commission.percent)}"
        else -> "§c${formatPercent(commission.percent)}"
    }

    private fun formatPercent(percent: Double): String =
        "%.1f".format(Locale.US, percent).removeSuffix(".0") + "%"
}
