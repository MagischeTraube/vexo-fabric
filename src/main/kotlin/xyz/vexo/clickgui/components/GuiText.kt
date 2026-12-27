package xyz.vexo.clickgui.components

import gg.essential.elementa.components.UIText
import gg.essential.elementa.components.UIWrappedText
import gg.essential.elementa.components.input.UITextInput
import gg.essential.elementa.font.FontProvider
import xyz.vexo.clickgui.theme.GuiFont

class GuiText(text: String = "", font: FontProvider = GuiFont.regular) : UIText(text, shadow = false) {
    init {
        setFontProvider(font)
    }
}

fun guiWrappedText(text: String) = UIWrappedText(text, shadow = false, lineSpacing = 12.5f)
    .apply { setFontProvider(GuiFont.regular) }

fun guiTextInput(placeholder: String) = UITextInput(placeholder, shadow = false)
    .apply { setFontProvider(GuiFont.regular) }
