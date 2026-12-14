package xyz.vexo.features.impl.misc

import xyz.vexo.features.Module
import xyz.vexo.config.impl.BooleanSetting
import xyz.vexo.config.impl.SelectorSetting
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.KeybindEvent
import com.mojang.blaze3d.platform.InputConstants
import xyz.vexo.Vexo.mc
import xyz.vexo.features.impl.misc.screenshots.ScreenshotHud
import xyz.vexo.features.impl.misc.screenshots.ScreenshotScreen
import xyz.vexo.config.impl.KeybindSetting
import xyz.vexo.config.impl.SelectorOption

object ScreenshotActions : Module(
    name = "Screenshot Actions",
    description = "Adds actions to screenshot messages in the chat",
    toggled = false
) {
    enum class SaveMode(
        override val displayName: String
    ): SelectorOption {
        ALWAYS("Always"),
        ONLY_EDITED("Only Edited"),
        NEVER("Never")
    }

    val saveMode by SelectorSetting(
        "Save Mode",
        description = "Whether to save screenshots at all",
        default = SaveMode.ALWAYS
    )

    val autoCopyToClipboard by BooleanSetting(
        "Auto Copy to Clipboard",
        description = "Automatically copy the saved screenshot to your clipboard",
        default = false
    )

    val editableSelection by BooleanSetting(
        "Editable Screenshot",
        description = "Draw rectangles or crop the screenshot before saving",
        default = true
    )

    enum class EnterAction(
        override val displayName: String
    ) : SelectorOption {
        SAVE_SELECTION("Save Selection"),
        SAVE_SELECTION_COPY("Save Selection + Copy"),
        SAVE_FULL("Save Full"),
        SAVE_FULL_COPY("Save Full + Copy"),
        COPY_SELECTION("Copy Selection"),
        COPY_FULL("Copy Full")
    }

    val enterAction by SelectorSetting(
        "Enter Action",
        description = "Which action is triggered when pressing Enter in the screenshot HUD",
        default = EnterAction.SAVE_SELECTION
    )

    val screenshotKeybind by KeybindSetting(
        "Screenshot Keybind",
        description = "Keybind to open screenshot hud",
        default = InputConstants.KEY_F6
    )

    @JvmStatic
    var displayScreenshotHud = false

    @EventHandler
    fun onKeyPress(event: KeybindEvent) {
        if (event.key.value == screenshotKeybind) {
            if (mc.gui.screen() is ScreenshotScreen) return
            val previousScreen = mc.gui.screen()
            val renderTarget   = mc.gameRenderer.mainRenderTarget()
            displayScreenshotHud = true
            ScreenshotHud.reset()

            ScreenshotHud.updateBackgroundImage(renderTarget) {
                if (mc.gui.screen() == null || mc.gui.screen() !is ScreenshotScreen) {
                    mc.gui.setScreen(ScreenshotScreen(previousScreen))
                }
            }
        }
    }
}
