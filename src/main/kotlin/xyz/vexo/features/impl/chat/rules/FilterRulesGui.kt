package xyz.vexo.features.impl.chat.rules

import net.minecraft.client.gui.screens.Screen
import xyz.vexo.Vexo.mc
import xyz.vexo.clickgui.clickGuiHeight
import xyz.vexo.clickgui.clickGuiScale
import xyz.vexo.clickgui.clickGuiWidth
import xyz.vexo.clickgui.components.ConfirmButton
import xyz.vexo.clickgui.components.ToggleSwitch
import xyz.vexo.clickgui.components.accentButton
import xyz.vexo.clickgui.components.divider
import xyz.vexo.clickgui.components.navButton
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.features.impl.chat.filter.MessagePattern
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

class FilterRulesGui(
    private val previousScreen: Screen?,
    private var builtInTab: Boolean = false
) : UiScreen("Filter Rules") {
    override val scale get() = clickGuiScale()

    private val content = stack {
        width = Size.Fill
        height = Size.Fill
    }

    /** The rule in the editor and its edited copy, which is taken over when the editor is left. */
    private var editing: Pair<FilterRule, FilterRule>? = null

    private val frame = column {
        background(6, Theme::windowBorder, Theme::window)
        onClick = {}
        +createHeader()
        +divider()
        +content
    }

    init {
        root.background(color = Theme::overlayScrim)
        root.add(frame)
        showList()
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
        +ToggleSwitch { CustomFilterRules.enabled }.apply {
            tooltip = "Turns all your rules on or off"
            onClick = { CustomFilterRules.toggle() }
        }
        +stack {
            width = 22.units
            height = 22.units
            background(4) { if (hovered) Theme.accent() else Theme.control() }
            onClick = { onClose() }
            +Text("×", 1.4f)
        }
    }

    private fun applyEdit() {
        editing?.let { (rule, draft) -> RuleStore.apply(draft, rule) }
        editing = null
    }

    private fun show(view: Element) {
        applyEdit()
        focus(null)
        content.clear()
        content.add(view)
    }

    private fun showList() {
        applyEdit()
        show(createList())
    }

    private fun openTab(builtIn: Boolean) {
        builtInTab = builtIn
        showList()
    }

    private fun showCategory(category: BuiltInCategory): Unit =
        show(BuiltInCategoryView(category, ::changeBuiltIn, ::showList))

    private fun changeBuiltIn(pattern: Regex) {
        BuiltInRules.setOff(pattern, true)
        val rule = FilterRule(BuiltInRules.readable(pattern), builtInRegex = pattern.pattern)
        RuleStore.add(rule)
        if (!CustomFilterRules.enabled) CustomFilterRules.toggle()
        builtInTab = false
        showEditor(rule)
    }

    private fun showEditor(rule: FilterRule, draft: FilterRule = rule.copy(), example: String = "") {
        show(RuleEditorView(draft, example, { showPicker(rule, draft) }, ::showList))
        editing = rule to draft
    }

    private fun showPicker(rule: FilterRule, draft: FilterRule): Unit = show(ChatPickerView(
        onPick = { message ->
            draft.text = MessagePattern.similarTo(message).text
            showEditor(rule, draft, message)
        },
        onBack = { showEditor(rule, draft) }
    ))

    private fun createList() = column {
        width = Size.Fill
        height = Size.Fill
        padding = insets(12, 8)
        gap = 8f
        +row {
            width = Size.Fill
            gap = 6f
            +navButton("My Rules", { !builtInTab }) { openTab(false) }
            +navButton("Built-in Rules", { builtInTab }) { openTab(true) }
        }
        if (builtInTab) +builtInList(::showCategory) else addOwnRules()
    }

    private fun Element.addOwnRules() {
        +ScrollArea().apply {
            padding = Insets(right = 10f)
            gap = 3f
            if (RuleStore.rules.isEmpty()) {
                +Text("You have no rules yet. Click New Rule to make your first one.", color = Theme::textMuted)
            }
            RuleStore.rules.forEach { +createRuleRow(it) }
        }
        +accentButton("New Rule") { showEditor(FilterRule("")) }
    }

    private fun createRuleRow(rule: FilterRule) = row {
        width = Size.Fill
        height = 34.units
        padding = insets(horizontal = 8)
        gap = 8f
        background(4) { if (hovered) Theme.moduleRowHover() else Theme.moduleRow() }
        onClick = { showEditor(rule) }
        +ToggleSwitch { rule.enabled }.apply {
            onClick = {
                rule.enabled = !rule.enabled
                RuleStore.save()
            }
        }
        +column {
            width = Size.Fill
            gap = 3f
            +Text(rule.text).apply { width = Size.Fill }
            +Text(color = Theme::textMuted) { rule.replacement?.let { "Changed to: $it" } ?: "Hidden" }
                .apply { width = Size.Fill }
        }
        +ConfirmButton("Delete") {
            RuleStore.remove(rule)
            showList()
        }
    }

    override fun removed() {
        super.removed()
        applyEdit()
    }

    override fun onClose() = mc.gui.setScreen(previousScreen)
}
