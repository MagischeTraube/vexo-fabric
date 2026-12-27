package xyz.vexo.clickgui.theme

import gg.essential.elementa.font.DefaultFonts
import gg.essential.elementa.font.FontProvider
import xyz.vexo.utils.logError

object GuiFont {
    val regular: FontProvider by lazy { loadOrVanilla("/assets/vexo/fonts/Inter-Medium.ttf") }
    val bold: FontProvider by lazy { loadOrVanilla("/assets/vexo/fonts/Inter-SemiBold.ttf") }

    private fun loadOrVanilla(resource: String): FontProvider = try {
        SmoothFont(resource)
    } catch (e: Throwable) {
        logError(Exception("Could not load $resource", e), this)
        DefaultFonts.VANILLA_FONT_RENDERER
    }
}
