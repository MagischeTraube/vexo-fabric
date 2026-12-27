package xyz.vexo.ui

import com.mojang.blaze3d.platform.InputConstants
import kotlin.math.abs
import net.minecraft.client.gui.font.TextFieldHelper
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import xyz.vexo.Vexo.mc
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.clickgui.theme.Theme.withAlpha

class TextInput(
    initialText: String = "",
    private val placeholder: String = "",
    private val onChange: (String) -> Unit = {}
) : Element() {
    /** Called when the input loses the focus, which also happens on Enter. */
    var onDone: () -> Unit = {}

    var text = initialText
        set(value) {
            if (field == value) return
            field = value
            onChange(value)
        }

    private val font = SmoothFont.REGULAR
    private val editor = TextFieldHelper(
        { text }, { text = it },
        { mc.keyboardHandler.clipboard.filterNot(Char::isISOControl) }, { mc.keyboardHandler.clipboard = it },
        { true }
    )
    private var scroll = 0f

    init {
        width = Size.Fill
        height = SmoothFont.LINE_HEIGHT.units
    }

    /** Replaces the text without calling [onChange] for the same text, and moves the cursor behind it. */
    fun replaceText(newText: String) {
        text = newText
        editor.setCursorToEnd()
    }

    override fun onPress(x: Float, y: Float, button: Int): Boolean {
        screen.focus(this)
        editor.setCursorPos(indexAt(x), false)
        return true
    }

    override fun onDrag(x: Float, y: Float) = editor.setCursorPos(indexAt(x), true)

    override fun onKey(event: KeyEvent): Boolean {
        if (event.isEscape) return false
        if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) screen.focus(null)
        else editor.keyPressed(event)
        return true
    }

    override fun onChar(event: CharacterEvent) {
        editor.charTyped(event)
    }

    override fun onFocusChanged(focused: Boolean) {
        if (focused) return mc.textInputManager().startTextInput(this)
        mc.textInputManager().stopTextInput(this)
        editor.setCursorToEnd()
        scroll = 0f
        onDone()
    }

    override fun drawContent(canvas: Canvas) = canvas.clip(left, top - 2, actualWidth + 1, actualHeight + 4) {
        if (focused) keepCursorVisible()
        val textLeft = left - scroll
        if (focused && editor.isSelecting) {
            val start = widthUntil(minOf(editor.cursorPos, editor.selectionPos))
            val end = widthUntil(maxOf(editor.cursorPos, editor.selectionPos))
            canvas.fill(textLeft + start, top - 1, end - start, actualHeight + 2, Theme.accent().withAlpha(120))
        }
        if (text.isEmpty()) font.draw(canvas, placeholder, left, top, 1f, Theme.textMuted())
        else font.draw(canvas, text, textLeft, top, 1f, Theme.textPrimary())
        if (focused && System.currentTimeMillis() / BLINK_MS % 2 == 0L) {
            canvas.fill(textLeft + widthUntil(editor.cursorPos), top, 1f, actualHeight, Theme.textPrimary())
        }
    }

    private fun keepCursorVisible() {
        val cursor = widthUntil(editor.cursorPos)
        val maxScroll = (font.width(text) - actualWidth).coerceAtLeast(0f)
        scroll = scroll.coerceIn((cursor - actualWidth).coerceAtLeast(0f), cursor).coerceAtMost(maxScroll)
    }

    private fun widthUntil(index: Int) = font.width(text.take(index))

    private fun indexAt(x: Float): Int = (0..text.length).minBy { abs(left - scroll + widthUntil(it) - x) }

    private companion object {
        const val BLINK_MS = 500
    }
}
