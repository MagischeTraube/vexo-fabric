package xyz.vexo.features.impl.misc.inventorypresets

import com.google.gson.JsonObject

/** Older versions stored presets by name, and the setup in use separately from them. */
fun isLegacyFormat(group: JsonObject?): Boolean = group?.get("presets")?.isJsonArray != true

fun <K> parseLegacyPresets(json: JsonObject, parseBinds: (JsonObject) -> Map<K, Int>): List<Preset<K>> =
    json.entrySet().map { (name, binds) -> Preset(name, parseBinds(binds.asJsonObject)) }

/** Keeps the setup that was in use, as a new preset if it differs from the active one. */
fun <K> PresetGroup<K>.adoptLegacySetup(setup: Map<K, Int>) {
    if (setup == active?.binds.orEmpty()) return
    activate(null)
    if (setup.isNotEmpty()) create("Current", setup)
}

/** The loadout keys were module settings. */
fun readLegacyLoadoutKeys(config: JsonObject?): Map<String, Int> {
    val settings = config?.getAsJsonObject("modules")?.getAsJsonObject("Inventory Presets")?.getAsJsonObject("settings")
        ?: return emptyMap()
    val settingNames = LOADOUT_SLOT_KEYS.mapIndexed { index, key -> key to "Loadout ${index + 1}" } +
        (PREVIOUS_PAGE_KEY to "Loadout Prev Page") + (NEXT_PAGE_KEY to "Loadout Next Page")
    return settingNames
        .associate { (key, settingName) -> key to (settings.get(settingName)?.asInt ?: UNBOUND) }
        .filterValues { it != UNBOUND }
}
