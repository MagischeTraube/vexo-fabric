package xyz.vexo.features.impl.chat.rules

import xyz.vexo.clickgui.components.button
import xyz.vexo.clickgui.components.divider
import xyz.vexo.clickgui.components.settings.createSettingRow
import xyz.vexo.clickgui.components.textField
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.config.impl.SelectorOption
import xyz.vexo.config.impl.SelectorSetting
import xyz.vexo.ui.Direction
import xyz.vexo.ui.Element
import xyz.vexo.ui.Insets
import xyz.vexo.ui.ScrollArea
import xyz.vexo.ui.Size
import xyz.vexo.ui.Text
import xyz.vexo.ui.TextInput
import xyz.vexo.ui.WrappedText
import xyz.vexo.ui.column
import xyz.vexo.ui.insets
import xyz.vexo.ui.row
import xyz.vexo.utils.removeFormatting

class RuleEditorView(
    private val rule: FilterRule,
    example: String,
    onPickFromChat: () -> Unit,
    onBack: () -> Unit
) : Element(Direction.COLUMN) {
    private enum class Action(override val displayName: String) : SelectorOption {
        HIDE("Hide it"),
        REPLACE("Change it")
    }

    private var testMessage = example

    init {
        width = Size.Fill
        height = Size.Fill
        padding = insets(12, 8)
        gap = 8f
        +row {
            gap = 6f
            +button("< Back", onClick = onBack)
            if (rule.builtInRegex == null) +button("Pick from chat", Theme::accent, Theme::accentHover, onPickFromChat)
        }
        +ScrollArea().apply {
            padding = Insets(right = 10f)
            gap = 8f
            if (rule.builtInRegex == null) addMessageField() else addBuiltInMessage()
            +createSettingRow(createActionSetting())
            +createField("Show this instead", "&6SOLD!", rule.replacement.orEmpty()) { rule.replacement = it }.apply { visible = { rule.replacement != null } }
            +WrappedText(
                "Colors: &a green, &c red, &6 gold, &b blue. " + keepOldTextHint(),
                Theme::textMuted
            ).apply {
                width = Size.Fill
                visible = { rule.replacement != null }
            }
            +divider()
            +createField("Try it out", "Paste a chat message here", testMessage) { testMessage = it }
            +Text(color = Theme::textMuted, text = ::testResult).apply { width = Size.Fill }
        }
    }

    private fun Element.addMessageField() {
        +createField("Which message? (a part of it is enough)", "You sold * for * coins", rule.text) { rule.text = it }
        +WrappedText("Put a * where the text changes every time, like numbers or names.", Theme::textMuted)
            .apply { width = Size.Fill }
        +WrappedText("Not saved: type some text besides * so the rule does not catch everything.", Theme::accent)
            .apply {
                width = Size.Fill
                visible = { !rule.isValid }
            }
    }

    private fun Element.addBuiltInMessage() {
        +WrappedText("Built-in message: ${rule.text}", Theme::textMuted).apply { width = Size.Fill }
    }

    private fun keepOldTextHint() =
        if (rule.builtInRegex == null) {
            "To keep a part of the old message, write {item} instead of * above and use {item} here too."
        } else {
            "{message} stands for the old message."
        }

    private fun createActionSetting() =
        SelectorSetting("What should happen?", "Hide the message, or show your own text instead", if (rule.replacement == null) Action.HIDE else Action.REPLACE)
            .apply {
                onChange = { rule.replacement = if (it == Action.HIDE) null else rule.replacement.orEmpty() }
            }

    private fun createField(label: String, placeholder: String, initial: String, onChange: (String) -> Unit) = column {
        width = Size.Fill
        gap = 4f
        +Text(label)
        +textField(TextInput(initial, placeholder, onChange))
    }

    private fun testResult(): String = when {
        testMessage.isBlank() -> ""
        !rule.matches(testMessage) -> "This rule would not catch that message."
        else -> rule.replacementFor(testMessage)?.let { "Becomes: ${it.removeFormatting()}" } ?: "The message is hidden."
    }
}
