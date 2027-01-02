package xyz.vexo.features.impl.mining.upgrades

import java.awt.Color
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import net.minecraft.world.item.ItemStack
import xyz.vexo.Vexo
import xyz.vexo.Vexo.mc
import xyz.vexo.clickgui.clickGuiHeight
import xyz.vexo.clickgui.clickGuiScale
import xyz.vexo.clickgui.clickGuiWidth
import xyz.vexo.clickgui.components.divider
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.ui.Canvas
import xyz.vexo.ui.Element
import xyz.vexo.ui.Insets
import xyz.vexo.ui.ScrollArea
import xyz.vexo.ui.Size
import xyz.vexo.ui.SmoothFont
import xyz.vexo.ui.Text
import xyz.vexo.ui.UiScreen
import xyz.vexo.ui.column
import xyz.vexo.ui.insets
import xyz.vexo.ui.row
import xyz.vexo.ui.stack
import xyz.vexo.ui.units
import xyz.vexo.utils.MiningUtils
import xyz.vexo.utils.formatCoins
import xyz.vexo.utils.formatNumber
import xyz.vexo.utils.logError
import xyz.vexo.utils.rarityColor

/**
 * Opened with `/vexo upgrades`: what to buy next for more mining profit.
 * A click on an upgrade marks it as obtained, which hides it until the obtained ones are shown.
 */
class UpgradeGui : UiScreen("Mining Upgrades") {
    override val scale get() = clickGuiScale()

    /** [lowestFirst] and [highestFirst] describe the two sort orders. */
    private enum class SortColumn(
        val label: String,
        val width: Float,
        val lowestFirst: String,
        val highestFirst: String,
        val value: (Suggestion) -> Double
    ) {
        PRICE("Price", 66f, "cheapest first", "most expensive first", { it.price }),
        PROFIT("Profit", 82f, "lowest first", "highest first", { it.coinsPerHour }),
        PAYBACK("Pays off in", 92f, "fastest first", "slowest first", { it.paybackHours })
    }

    private var planning: Job? = null
    private var sortColumn = SortColumn.PAYBACK
    private var sortDescending = false
    private var showObtained = false

    private var plan: UpgradePlan? = null
    private var message = "Loading..."
    private var warning = ""

    private val list = ScrollArea().apply { padding = Insets(right = SCROLL_BAR_SPACE) }

    private val frame = column {
        background(6, Theme::windowBorder, Theme::window)
        onClick = {}
        +createHeader()
        +divider()
        +createControls()
        +createColumnLabels()
        +divider()
        +list
    }

    init {
        root.background(color = Theme::overlayScrim)
        root.add(frame)
        showUpgrades()
        loadPlan()
    }

    override fun beforeLayout() {
        frame.width = (clickGuiWidth / scale).units
        frame.height = (clickGuiHeight / scale).units
    }

    /** Works out the plan in the background, as it runs the Mineshaft model for every upgrade. */
    private fun loadPlan() {
        val scan = MiningUtils.miningStats
        if (scan?.mining?.gear.isNullOrEmpty()) return showMessage("Run /vexo miningstats first, so your stats and gear are known")
        val marks = ObtainedUpgrades.all
        planning?.cancel()
        planning = Vexo.scope.launch {
            UpgradeCatalog.load()
            val items = PlayerItems.fetch()
            val created = runCatching { UpgradePlan.create(scan, items ?: PlayerItems(), marks) }.onFailure { logError(it, this@UpgradeGui) }.getOrNull()
            ensureActive()
            mc.execute {
                if (UpgradeCatalog.entries.isEmpty() || created == null) showMessage("The upgrades could not be loaded, try again later")
                else {
                    plan = created
                    warning = when {
                        items == null -> "Your items could not be loaded"
                        !items.inventoryApi -> "Your inventory API is off"
                        else -> ""
                    }
                    showUpgrades()
                }
            }
        }
    }

    private fun showMessage(text: String) {
        plan = null
        message = text
        showUpgrades()
    }

    private fun showUpgrades() {
        list.clear()
        val plan = plan ?: return list.add(createSectionTitle(message))
        val (unused, missing) = sorted(plan.suggestions).partition { it.isOwned }
        val totals = plan.totalsAfter(unused + missing)
        if (showObtained && plan.obtained.isNotEmpty()) {
            list.add(createSectionTitle("Obtained"))
            plan.obtained.forEach { list.add(createObtainedRow(it)) }
        }
        if (unused.isNotEmpty()) {
            list.add(createSectionTitle("You have these but don't use them"))
            unused.zip(totals).forEach { (suggestion, total) -> list.add(createUnusedRow(suggestion, total)) }
        }
        if (unused.isNotEmpty() || showObtained && plan.obtained.isNotEmpty()) list.add(createSectionTitle("Still to buy"))
        if (missing.isEmpty()) list.add(createSectionTitle("No upgrade gives more profit"))
        missing.zip(totals.drop(unused.size)).forEachIndexed { index, (suggestion, total) ->
            list.add(createMissingRow(suggestion, index + 1, missing.size, total))
        }
    }

    private fun sorted(suggestions: List<Suggestion>) =
        if (sortDescending) suggestions.sortedByDescending(sortColumn.value) else suggestions.sortedBy(sortColumn.value)

    /** The first click shows the best upgrades on top, the next one turns the order around. */
    private fun sortBy(column: SortColumn) {
        sortDescending = if (column == sortColumn) !sortDescending else column == SortColumn.PROFIT
        sortColumn = column
        showUpgrades()
    }

    private fun markObtained(suggestion: Suggestion) {
        ObtainedUpgrades.add(suggestion.upgrade.key)
        loadPlan()
    }

    private fun unmarkObtained(key: String) {
        ObtainedUpgrades.remove(key)
        loadPlan()
    }

    private fun toggleShowObtained() {
        showObtained = !showObtained
        list.jumpTo(0f)
        showUpgrades()
    }

    private fun createHeader() = row {
        width = Size.Fill
        height = 37.units
        padding = Insets(left = 14f, right = 12f)
        gap = 8f
        +Text("VEXO", 2f, SmoothFont.BOLD, Theme::accent)
        +stack {
            width = Size.Fill
            padding = Insets(top = 5f)
            +Text(title.string, color = Theme::textMuted).apply { width = Size.Fill }
        }
        +stack {
            width = 22.units
            height = 22.units
            background(4) { if (hovered) Theme.accent() else Theme.control() }
            onClick = { onClose() }
            +Text("×", 1.4f)
        }
    }

    private fun createControls() = row {
        width = Size.Fill
        padding = Insets(left = 14f, top = 12f, right = 14f, bottom = 8f)
        gap = 8f
        +Text("Profit", color = Theme::textMuted)
        +Text { plan?.let { "${formatCoins(it.coinsPerHour, largeDecimals = 1)}/h" } ?: "-" }
        +stack {
            width = Size.Fill
            +Text(color = Theme::textMuted) { warning }.apply { width = Size.Fill }
        }
        +stack {
            width = 160.units
            height = 20.units
            background(4) { if (hovered) Theme.accent() else Theme.control() }
            onClick = { toggleShowObtained() }
            +Text { "${if (showObtained) "Hide" else "Show"} obtained items (${plan?.obtained?.size ?: 0})" }
        }
    }

    private fun createColumnLabels() = row {
        width = Size.Fill
        height = 40.units
        padding = Insets(left = ROW_INSET, right = SCROLL_BAR_SPACE, bottom = 4f)
        +stack {
            width = Size.Fill
            +Text(color = Theme::textMuted) {
                "Sorted by: ${sortColumn.label} (${if (sortDescending) sortColumn.highestFirst else sortColumn.lowestFirst})"
            }.apply { width = Size.Fill }
        }
        SortColumn.entries.forEach { +createSortButton(it) }
        +Text("Total", color = Theme::textMuted).apply { width = TOTAL_WIDTH.units }
    }

    private fun createSortButton(column: SortColumn): Element = row {
        width = column.width.units
        +row {
            fun isSelected() = column == sortColumn
            width = (column.width - BUTTON_GAP).units
            height = 20.units
            padding = insets(horizontal = CELL_INSET)
            background(4) { if (isSelected()) Theme.accent() else if (hovered) Theme.accentHover() else Theme.control() }
            onClick = { sortBy(column) }
            +Text(column.label).apply { width = Size.Fill }
            +SortArrow(column)
        }
    }

    private fun createSectionTitle(title: String) = row {
        width = Size.Fill
        height = 22.units
        padding = Insets(left = ROW_INSET, top = 4f)
        +Text(title, font = SmoothFont.BOLD, color = Theme::textMuted)
    }

    private fun createMissingRow(suggestion: Suggestion, number: Int, count: Int, total: Double) =
        createSuggestionRow(suggestion, total) { isRowHovered -> StepMarker(number, count, isRowHovered) }

    private fun createUnusedRow(suggestion: Suggestion, total: Double) = createSuggestionRow(suggestion, total) { ObtainedMarker() }

    private fun createSuggestionRow(
        suggestion: Suggestion,
        total: Double,
        createMarker: (isRowHovered: () -> Boolean) -> Element
    ) = createRow(
        entry = suggestion.upgrade.entry,
        note = suggestion.upgrade.note,
        nameColor = { rarityColor(suggestion.upgrade.entry.rarity) },
        onClick = { markObtained(suggestion) },
        createMarker = createMarker
    ).apply {
        +createCell(SortColumn.PRICE.width, formatCoins(suggestion.price, largeDecimals = 1))
        +createCell(SortColumn.PROFIT.width, "+${formatCoins(suggestion.coinsPerHour, largeDecimals = 1)}/h", Theme::success)
        +createCell(SortColumn.PAYBACK.width, formatHours(suggestion.paybackHours))
        +Text("${formatCoins(total, largeDecimals = 1)}/h").apply { width = TOTAL_WIDTH.units }
    }

    /** Only what the user marked can be taken back, the rest was found by the scan. */
    private fun createObtainedRow(item: ObtainedItem) = createRow(
        entry = item.entry,
        note = item.note,
        nameColor = Theme::textMuted,
        onClick = item.markedKey?.let { key -> { unmarkObtained(key) } },
        createMarker = { ObtainedMarker() }
    ).apply {
        +Text(if (item.markedKey == null) "Scanned" else "Obtained", color = Theme::success).apply { width = TOTAL_WIDTH.units }
    }

    private fun createRow(
        entry: CatalogEntry,
        note: String,
        nameColor: () -> Color,
        onClick: (() -> Unit)?,
        createMarker: (isRowHovered: () -> Boolean) -> Element
    ): Element = row {
        width = Size.Fill
        height = ROW_HEIGHT.units
        padding = Insets(left = ROW_INSET)
        if (onClick != null) {
            background { Theme.rowHighlight(if (hovered) 18 else 0) }
            this.onClick = { onClick() }
        }
        +createMarker { hovered }
        +stack {
            padding = Insets(left = ICON_INSET)
            +ItemIcon(entry.createIcon())
        }
        +column {
            width = Size.Fill
            padding = Insets(left = NAME_INSET, right = 6f)
            gap = 2f
            +Text(entry.name, color = nameColor).apply { width = Size.Fill }
            if (note.isNotEmpty()) +Text(note, 0.8f, color = Theme::textMuted).apply { width = Size.Fill }
        }
    }

    private fun createCell(cellWidth: Float, text: String, color: () -> Color = Theme::textPrimary) = stack {
        width = cellWidth.units
        padding = Insets(left = CELL_INSET)
        +Text(text, color = color).apply { width = Size.Fill }
    }

    private fun formatHours(hours: Double) = when {
        hours == 0.0 -> "0h"
        hours < 0.1 -> "<0.1h"
        hours < 10 -> "${formatNumber(hours, 1)}h"
        else -> "${formatNumber(hours, 0, grouping = true)}h"
    }

    /** Points up when the lowest value is on top. Columns that are not sorted by show both directions. */
    private inner class SortArrow(private val column: SortColumn) : Element() {
        init {
            width = (2 * ARROW_ROWS - 1).units
            height = (2 * ARROW_ROWS + 1).units
        }

        override fun drawContent(canvas: Canvas) {
            val isSelected = column == sortColumn
            if (!isSelected || !sortDescending) drawArrow(canvas, pointsUp = true, if (isSelected) ARROW_ROWS / 2f else 0f)
            if (!isSelected || sortDescending) drawArrow(canvas, pointsUp = false, if (isSelected) ARROW_ROWS / 2f else ARROW_ROWS + 1f)
        }

        private fun drawArrow(canvas: Canvas, pointsUp: Boolean, offset: Float) = repeat(ARROW_ROWS) { row ->
            val inset = if (pointsUp) ARROW_ROWS - 1 - row else row
            canvas.fill(left + inset, top + offset + row, actualWidth - 2 * inset, 1f, Theme.textPrimary())
        }
    }

    private class ItemIcon(private val item: ItemStack) : Element() {
        init {
            width = ICON_SIZE.units
            height = ICON_SIZE.units
        }

        override fun drawContent(canvas: Canvas) = canvas.item(item, left, top, ICON_SIZE)
    }

    private companion object {
        const val SCROLL_BAR_SPACE = 10f
        const val NAME_INSET = 10f
        const val ROW_HEIGHT = 34f
        const val ICON_SIZE = 26f
        const val ARROW_ROWS = 3
        const val ICON_INSET = 10f
        const val ROW_INSET = 14f
        const val CELL_INSET = 7f
        const val BUTTON_GAP = 8f
        const val TOTAL_WIDTH = 58f
    }
}
