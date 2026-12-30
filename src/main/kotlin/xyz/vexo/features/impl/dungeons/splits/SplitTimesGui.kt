package xyz.vexo.features.impl.dungeons.splits

import net.minecraft.client.gui.screens.Screen
import xyz.vexo.Vexo.mc
import xyz.vexo.clickgui.clickGuiHeight
import xyz.vexo.clickgui.clickGuiScale
import xyz.vexo.clickgui.clickGuiWidth
import xyz.vexo.clickgui.components.divider
import xyz.vexo.clickgui.components.navButton
import xyz.vexo.clickgui.components.textField
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.features.impl.dungeons.DungeonSplits
import xyz.vexo.ui.Element
import xyz.vexo.ui.Insets
import xyz.vexo.ui.ScrollArea
import xyz.vexo.ui.Size
import xyz.vexo.ui.SmoothFont
import xyz.vexo.ui.Text
import xyz.vexo.ui.TextInput
import xyz.vexo.ui.UiScreen
import xyz.vexo.ui.column
import xyz.vexo.ui.insets
import xyz.vexo.ui.row
import xyz.vexo.ui.stack
import xyz.vexo.ui.units
import xyz.vexo.utils.DungeonFloor
import xyz.vexo.utils.PersonalBest
import xyz.vexo.utils.SplitsManager
import xyz.vexo.utils.formatTime
import xyz.vexo.utils.parseTime
import xyz.vexo.utils.removeFormatting

class SplitTimesGui(private val previousScreen: Screen?) : UiScreen("Split Times") {
    override val scale get() = clickGuiScale()

    private enum class Page(val label: String, val hint: String, val stores: Map<DungeonFloor, PersonalBest>) {
        PERSONAL_BESTS(
            "Personal Bests",
            "Your best time per split, e.g. 1m 23.45s. Leave empty to clear it.",
            DungeonSplits.dungeonPBs
        ),
        TARGETS(
            "Targets",
            "Used by the Dynamic (Target) color scheme. Leave empty to clear it.",
            DungeonSplits.dungeonTargets
        )
    }

    private var page = Page.PERSONAL_BESTS
    private var floor = SplitsManager.currentDungeonFloor()?.takeIf { it != DungeonFloor.E } ?: DungeonFloor.F7

    private val content = stack {
        width = Size.Fill
        height = Size.Fill
    }

    private val frame = column {
        background(6, Theme::windowBorder, Theme::window)
        onClick = {}
        +createHeader()
        +divider()
        +row {
            width = Size.Fill
            height = Size.Fill
            +createSidebar()
            +divider().apply {
                width = 1.units
                height = Size.Fill
            }
            +content
        }
    }

    init {
        root.background(color = Theme::overlayScrim)
        root.add(frame)
        showTimes()
    }

    override fun beforeLayout() {
        frame.width = (clickGuiWidth / scale).units
        frame.height = (clickGuiHeight / scale).units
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

    private fun createSidebar() = column {
        width = 121.units
        height = Size.Fill
        padding = insets(8, 8)
        gap = 3f
        Page.entries.forEach { target -> +navButton(target.label, { page == target }) { showTimes(target = target) } }
    }

    private fun showTimes(target: Page = page, targetFloor: DungeonFloor = floor) {
        focus(null)
        page = target
        floor = targetFloor
        content.clear()
        content.add(createTimes())
    }

    private fun createTimes() = column {
        width = Size.Fill
        height = Size.Fill
        padding = insets(12, 8)
        gap = 6f
        +row {
            width = Size.Fill
            gap = 6f
            +createModeButton("Normal", master = false)
            +createModeButton("Master Mode", master = true)
        }
        +row {
            width = Size.Fill
            gap = 3f
            DungeonFloor.entries.filter { it != DungeonFloor.E && it.isMaster == floor.isMaster }.forEach { target ->
                +navButton(target.name, { floor == target }) { showTimes(targetFloor = target) }
            }
        }
        +Text(page.hint, color = Theme::textMuted).apply { width = Size.Fill }
        +ScrollArea().apply {
            padding = Insets(right = 10f)
            gap = 3f
            val times = page.stores.getValue(floor)
            SplitsManager.dungeonSplitNames(floor).forEach { +createTimeRow(times, it) }
        }
    }

    private fun createModeButton(label: String, master: Boolean) = navButton(label, { floor.isMaster == master }) {
        showTimes(targetFloor = DungeonFloor.valueOf((if (master) "M" else "F") + floor.number))
    }

    private fun createTimeRow(times: PersonalBest, split: String): Element = row {
        width = Size.Fill
        height = 30.units
        padding = insets(horizontal = 8)
        gap = 8f
        background(4) { if (hovered) Theme.moduleRowHover() else Theme.moduleRow() }
        +Text(split.removeFormatting()).apply { width = Size.Fill }
        +textField(createTimeInput(times, split)).apply { width = 110.units }
    }

    private fun createTimeInput(times: PersonalBest, split: String): TextInput {
        fun savedText() = times.get(split)?.let { formatTime((it * 1000).toLong(), 2) }.orEmpty()

        val input = TextInput(savedText(), "Not set")
        var textBeforeEdit = input.text
        input.onDone = {
            if (input.text != textBeforeEdit) {
                if (input.text.isBlank()) times.remove(split)
                else parseTime(input.text)?.let { times.set(split, it) }
            }
            input.replaceText(savedText())
            textBeforeEdit = input.text
        }
        return input
    }

    override fun onClose() = mc.gui.setScreen(previousScreen)
}
