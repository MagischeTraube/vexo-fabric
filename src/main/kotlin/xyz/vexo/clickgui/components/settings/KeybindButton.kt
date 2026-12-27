package xyz.vexo.clickgui.components.settings

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.input.KeyEvent
import org.lwjgl.sdl.SDLKeyboard
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.config.impl.KeybindSetting
import xyz.vexo.ui.Element
import xyz.vexo.ui.Text
import xyz.vexo.ui.units

/** Waits for a key while it is focused. */
class KeybindButton(private val setting: KeybindSetting) : Element() {

    init {
        width = 92.units
        height = 20.units
        background(4) {
            when {
                focused -> Theme.accent()
                hovered -> Theme.toggleOff()
                else -> Theme.control()
            }
        }
        onClick = { screen.focus(if (focused) null else this) }
        +Text { if (focused) "..." else keyName(setting.getCurrentValue()) }
    }

    override fun onKey(event: KeyEvent): Boolean {
        setting.updateValue(if (event.key() in UNBIND_KEYS) -1 else event.key())
        screen.focus(null)
        return true
    }

    private companion object {
        val UNBIND_KEYS = setOf(InputConstants.KEY_ESCAPE, InputConstants.KEY_DELETE, InputConstants.KEY_BACKSPACE)
    }
}

private val SPECIAL_KEYS = mapOf(
    InputConstants.KEY_SPACE to "SPACE",
    InputConstants.KEY_RETURN to "ENTER",
    InputConstants.KEY_TAB to "TAB",
    InputConstants.KEY_LSHIFT to "LSHIFT",
    InputConstants.KEY_RSHIFT to "RSHIFT",
    InputConstants.KEY_LCONTROL to "LCTRL",
    InputConstants.KEY_RCONTROL to "RCTRL",
    InputConstants.KEY_LALT to "LALT",
    InputConstants.KEY_RALT to "RALT",
    InputConstants.KEY_UP to "UP",
    InputConstants.KEY_DOWN to "DOWN",
    InputConstants.KEY_LEFT to "LEFT",
    InputConstants.KEY_RIGHT to "RIGHT"
)

fun keyName(key: Int): String {
    if (key == -1) return "None"
    return SPECIAL_KEYS[key] ?: SDLKeyboard.SDL_GetScancodeName(key)?.uppercase()?.ifEmpty { null } ?: "Key $key"
}
