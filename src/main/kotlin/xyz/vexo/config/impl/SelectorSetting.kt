package xyz.vexo.config.impl

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import xyz.vexo.config.Setting

/**
 * A selector setting backed by an enum.
 *
 * @param name The name of the setting.
 * @param description A description of the setting. Defaults to an empty string.
 * @param default The default enum value.
 * @param enumClass The enum class, used to resolve all valid options.
 */
class SelectorSetting<E>(
    name: String,
    description: String = "",
    default: E,
    private val enumClass: Class<E>,
) : Setting<E>(name, description, value = default)
        where E : Enum<E>, E : SelectorOption {

    val options: List<E> = enumClass.enumConstants.toList()

    override fun toJson(): JsonElement {
        return JsonPrimitive(getCurrentValue().name)
    }

    override fun fromJson(json: JsonElement) {
        if (json.isJsonPrimitive && json.asJsonPrimitive.isString) {
            options.firstOrNull { it.name == json.asString }?.let { updateValue(it) }
        }
    }

    companion object {
        inline operator fun <reified E> invoke(
            name: String,
            description: String = "",
            default: E,
        ) where E : Enum<E>, E : SelectorOption =
            SelectorSetting(name, description, default, E::class.java)
    }
}