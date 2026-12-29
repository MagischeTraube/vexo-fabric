package xyz.vexo.features.impl.chat.rules

import xyz.vexo.Vexo.mc
import xyz.vexo.clickgui.components.button
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.features.impl.chat.ChatStacking
import xyz.vexo.mixin.ChatComponentAccessor
import xyz.vexo.ui.Direction
import xyz.vexo.ui.Element
import xyz.vexo.ui.Insets
import xyz.vexo.ui.ScrollArea
import xyz.vexo.ui.Size
import xyz.vexo.ui.Text
import xyz.vexo.ui.insets
import xyz.vexo.ui.row
import xyz.vexo.ui.units
import xyz.vexo.utils.removeFormatting

private const val SHOWN_MESSAGES = 50

class ChatPickerView(onPick: (String) -> Unit, onBack: () -> Unit) : Element(Direction.COLUMN) {
    init {
        width = Size.Fill
        height = Size.Fill
        padding = insets(12, 8)
        gap = 8f
        +row {
            gap = 8f
            +button("< Back", onClick = onBack)
            +Text("Click the message you want a rule for")
        }
        +ScrollArea().apply {
            padding = Insets(right = 10f)
            gap = 3f
            val messages = recentMessages()
            if (messages.isEmpty()) +Text("Your chat is empty.", color = Theme::textMuted)
            messages.forEach { message -> +createMessageRow(message) { onPick(message) } }
        }
    }

    private fun createMessageRow(message: String, pick: () -> Unit) = row {
        width = Size.Fill
        height = 22.units
        padding = insets(horizontal = 8)
        background(4) { if (hovered) Theme.moduleRowHover() else Theme.moduleRow() }
        tooltip = message
        onClick = { pick() }
        +Text(message).apply { width = Size.Fill }
    }

    private fun recentMessages() = (mc.gui.hud.chat as ChatComponentAccessor).vexoAllMessages()
        .asSequence()
        .map { ChatStacking.withoutStackCounter(it.content().string.removeFormatting()) }
        .filter { it.isNotEmpty() }
        .distinct()
        .take(SHOWN_MESSAGES)
        .toList()
}
