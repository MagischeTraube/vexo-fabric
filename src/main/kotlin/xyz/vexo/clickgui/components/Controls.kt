package xyz.vexo.clickgui.components

import java.awt.Color
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.clickgui.theme.Theme.withAlpha
import xyz.vexo.ui.Element
import xyz.vexo.ui.Insets
import xyz.vexo.ui.Size
import xyz.vexo.ui.SmoothFont
import xyz.vexo.ui.Text
import xyz.vexo.ui.TextInput
import xyz.vexo.ui.insets
import xyz.vexo.ui.row
import xyz.vexo.ui.stack
import xyz.vexo.ui.units

private const val BUTTON_MIN_WIDTH = 56f
private const val SIDEBAR_BUTTON_HEIGHT = 22f

fun button(
    label: String,
    color: () -> Color = Theme::control,
    hoverColor: () -> Color = Theme::accent,
    onClick: () -> Unit
): Element = stack {
    val text = +Text(label)
    width = (text.preferredWidth() + 20f).coerceAtLeast(BUTTON_MIN_WIDTH).units
    height = 20.units
    background(4) { if (hovered) hoverColor() else color() }
    this.onClick = { onClick() }
}

/** Runs the action on the second click; clicking anywhere else cancels. */
class ConfirmButton(label: String, onConfirm: () -> Unit) : Element() {
    init {
        width = BUTTON_MIN_WIDTH.units
        height = 20.units
        background(4) {
            when {
                focused -> Theme.danger()
                hovered -> Theme.accent()
                else -> Theme.control()
            }
        }
        onClick = {
            if (focused) {
                screen.focus(null)
                onConfirm()
            } else {
                screen.focus(this)
            }
        }
        +Text { if (focused) "Sure?" else label }
    }
}

fun navButton(label: String, isSelected: () -> Boolean, onClick: () -> Unit): Element = row {
    width = Size.Fill
    height = SIDEBAR_BUTTON_HEIGHT.units
    padding = Insets(left = 10f)
    background(4) {
        when {
            isSelected() -> Theme.navButtonSelected()
            hovered -> Theme.navButtonHover()
            else -> Theme.navButton()
        }
    }
    this.onClick = { onClick() }
    +Text(label, color = { if (isSelected()) Theme.accentText() else Theme.textPrimary() })
}

fun accentButton(label: String, onClick: () -> Unit): Element = stack {
    width = Size.Fill
    height = SIDEBAR_BUTTON_HEIGHT.units
    background(4) { if (hovered) Theme.accentHover() else Theme.accent() }
    this.onClick = { onClick() }
    +Text(label, font = SmoothFont.BOLD, color = Theme::textOnAccent)
}

fun divider(): Element = stack {
    width = Size.Fill
    height = 1.units
    background(color = Theme::divider)
}

/** Box around a text input that glows while the input is focused. */
fun textField(input: TextInput, init: Element.() -> Unit = {}): Element = row {
    width = Size.Fill
    height = 22.units
    padding = insets(horizontal = 8)
    background(4, border = { if (input.focused) Theme.glow(200) else Theme.accent().withAlpha(0) }, Theme::control)
    onClick = { screen.focus(input) }
    init()
    +input
}
