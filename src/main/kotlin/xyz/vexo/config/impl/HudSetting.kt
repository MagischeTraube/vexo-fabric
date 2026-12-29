package xyz.vexo.config.impl

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import xyz.vexo.config.Setting
import xyz.vexo.hud.HudElement
import xyz.vexo.hud.HudManager

/**
 * A hud setting that can be configured in a module.
 *
 * @param name The name of the setting.
 * @param description A description of the setting. Defaults to an empty string.
 * @param defaultText The default text of the setting. Defaults to the name of the setting.
 * @param defaultScale The default render scale of the HUD. Defaults to 1. Set this to match the
 *        real in-game scale so the move-GUI preview reflects the actual size.
 */
class HudSetting(
    name: String,
    description: String = "",
    defaultText: String = name,
    defaultVisibility: Boolean = false,
    defaultScale: Float = 1f,
) : Setting<HudElement>(name, description, value = HudElement(name, defaultText, scale = defaultScale, initialVisible = defaultVisibility)) {

    init {
        HudManager.registerHud(this)
    }

    fun setScale(scale: Float) {
        getCurrentValue().scale = scale
    }

    fun setText(text: String) {
        getCurrentValue().text = text
    }

    fun setVisible(visible: Boolean) {
        getCurrentValue().visible = visible
    }

    /**
     * Checks if this HUD should be rendered.
     * Takes into account the visible flag, module state, and dependency conditions.
     */
    fun shouldRender(): Boolean {
        return getCurrentValue().visible && shouldShowInGui()
    }

    override fun toJson(): JsonObject {
        return JsonObject().apply {
            val pixelPosition = getCurrentValue().pixelPosition
            if (pixelPosition != null) {
                addProperty("x", pixelPosition.first)
                addProperty("y", pixelPosition.second)
            } else {
                addProperty("relativeX", getCurrentValue().relativeX)
                addProperty("relativeY", getCurrentValue().relativeY)
            }
            addProperty("text", getCurrentValue().text)
            addProperty("visible", getCurrentValue().visible)
            addProperty("scale", getCurrentValue().scale)
        }
    }

    override fun fromJson(json: JsonElement) {
        if (json.isJsonObject) {
            val obj = json.asJsonObject
            getCurrentValue().relativeX = obj.get("relativeX")?.asFloat ?: getCurrentValue().relativeX
            getCurrentValue().relativeY = obj.get("relativeY")?.asFloat ?: getCurrentValue().relativeY
            if (obj.has("x") && obj.has("y")) {
                getCurrentValue().pixelPosition = obj.get("x").asInt to obj.get("y").asInt
            }
            getCurrentValue().text = obj.get("text")?.asString ?: getCurrentValue().text
            getCurrentValue().visible = obj.get("visible")?.asBoolean ?: getCurrentValue().visible
            getCurrentValue().scale = obj.get("scale")?.asFloat ?: getCurrentValue().scale
        }
    }
}