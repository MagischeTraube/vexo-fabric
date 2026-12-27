package xyz.vexo.config.impl

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import java.awt.Color
import kotlin.reflect.KProperty
import xyz.vexo.config.Setting
import xyz.vexo.utils.ChromaColor

/**
 * A color setting that can be configured in a module.
 *
 * @param name The name of the setting.
 * @param description A description of the setting. Defaults to an empty string.
 * @param default The default value of the setting. Defaults to `Color.WHITE`.
 * @param allowAlpha Whether to allow alpha values in the color. Defaults to `true`.
 * @param allowChroma Whether the color may be animated. Only for colors that are read again every frame.
 */
class ColorSetting(
    name: String,
    description: String = "",
    default: Color = Color.WHITE,
    val allowAlpha: Boolean = true,
    val allowChroma: Boolean = true,
) : Setting<Color>(name, description, value = default) {
    var color = ChromaColor(default)
        get() = field.copy(base = value)
        set(newColor) {
            field = newColor
            updateValue(newColor.base)
        }

    override fun getCurrentValue(): Color = color.current

    override fun getValue(thisRef: Any?, property: KProperty<*>): Color = getCurrentValue()

    override fun toJson(): JsonObject {
        return JsonObject().apply {
            addProperty("r", value.red)
            addProperty("g", value.green)
            addProperty("b", value.blue)
            if (allowAlpha) addProperty("a", value.alpha)
            if (color.chroma) addProperty("chroma", true)
        }
    }

    override fun fromJson(json: JsonElement) {
        if (json.isJsonObject) {
            val obj = json.asJsonObject
            val r = obj.get("r")?.asInt ?: return
            val g = obj.get("g")?.asInt ?: return
            val b = obj.get("b")?.asInt ?: return
            val a = if (allowAlpha) obj.get("a")?.asInt ?: 255 else 255
            color = ChromaColor(Color(r, g, b, a), allowChroma && obj.get("chroma")?.asBoolean == true)
        }
    }

    fun getRGB(): Int = getCurrentValue().rgb
    fun getRGBA(): Int = (getCurrentValue().alpha shl 24) or (getCurrentValue().red shl 16) or (getCurrentValue().green shl 8) or getCurrentValue().blue
}