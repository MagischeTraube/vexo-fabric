package xyz.vexo.features.impl.misc.inventorypresets

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import xyz.vexo.config.impl.SelectorOption
import xyz.vexo.utils.Location

const val UNBOUND = -1

enum class AutoLoad(override val displayName: String, val location: Location?) : SelectorOption {
    NEVER("Never", null),
    DUNGEONS("Dungeons", Location.Dungeon),
    KUUDRA("Kuudra", Location.Kuudra),
    CRIMSON_ISLE("Crimson Isle", Location.CrimsonIsle),
    DWARVEN_MINES("Dwarven Mines", Location.DwarvenMines),
    CRYSTAL_HOLLOWS("Crystal Hollows", Location.CrystalHollows),
    MINESHAFT("Mineshaft", Location.Mineshaft),
    GARDEN("Garden", Location.Garden),
    THE_END("The End", Location.End),
    RIFT("The Rift", Location.Rift),
    HUB("Hub", Location.Hub)
}

class Preset<K>(var name: String, binds: Map<K, Int> = emptyMap()) {
    val binds: MutableMap<K, Int> = LinkedHashMap(binds)
    var loadKey = UNBOUND
    var autoLoad = AutoLoad.NEVER
}

/** Named presets of which at most one is active. Changes to the active preset apply right away. */
class PresetGroup<K>(
    val bindNoun: String,
    private val parseBindKey: (String) -> K?,
    private val onChange: () -> Unit
) {
    private val presets = mutableListOf<Preset<K>>()
    val all: List<Preset<K>> get() = presets

    var active: Preset<K>? = null
        private set

    fun update(change: () -> Unit) {
        change()
        onChange()
    }

    fun activate(preset: Preset<K>?) = update { active = preset }

    fun create(name: String = "New Preset", binds: Map<K, Int> = emptyMap()): Preset<K> {
        val preset = Preset(freeName(name), binds)
        update {
            presets += preset
            if (active == null) active = preset
        }
        return preset
    }

    fun duplicate(preset: Preset<K>): Preset<K> = create(preset.name, preset.binds)

    fun activeOrNew(): Preset<K> = active ?: create()

    fun delete(preset: Preset<K>) = update {
        presets -= preset
        if (active === preset) active = null
    }

    fun rename(preset: Preset<K>, newName: String) {
        if (newName.isNotBlank() && presets.none { it.name == newName }) update { preset.name = newName }
    }

    /** The preset to load for a key press. Presets that share a key take turns. */
    fun nextForKey(key: Int): Preset<K>? {
        val candidates = presets.filter { it.loadKey == key }
        if (key == UNBOUND || candidates.isEmpty()) return null
        return candidates[(candidates.indexOf(active) + 1) % candidates.size].takeIf { it !== active }
    }

    fun toJson() = JsonObject().apply {
        addProperty("active", active?.name.orEmpty())
        add("presets", JsonArray().apply { presets.forEach { add(toJson(it)) } })
    }

    private fun toJson(preset: Preset<K>) = JsonObject().apply {
        addProperty("name", preset.name)
        addProperty("loadKey", preset.loadKey)
        addProperty("autoLoad", preset.autoLoad.name)
        add("binds", JsonObject().apply { preset.binds.forEach { (key, value) -> addProperty(key.toString(), value) } })
    }

    fun load(json: JsonObject) {
        val savedPresets = json.get("presets") ?: return
        val loaded = if (savedPresets.isJsonArray) savedPresets.asJsonArray.map { parsePreset(it.asJsonObject) }
        else parseLegacyPresets(savedPresets.asJsonObject, ::parseBinds)
        presets.clear()
        presets += loaded
        val activeName = json.get("active")?.asString
        active = presets.firstOrNull { it.name == activeName }
    }

    private fun parsePreset(json: JsonObject) =
        Preset(json.get("name").asString, parseBinds(json.getAsJsonObject("binds"))).apply {
            loadKey = json.get("loadKey")?.asInt ?: UNBOUND
            autoLoad = AutoLoad.entries.firstOrNull { it.name == json.get("autoLoad")?.asString } ?: AutoLoad.NEVER
        }

    fun parseBinds(json: JsonObject): Map<K, Int> = buildMap {
        json.entrySet().forEach { (name, value) ->
            val key = parseBindKey(name)
            if (key != null && value.asInt != UNBOUND) put(key, value.asInt)
        }
    }

    private fun freeName(name: String): String =
        generateSequence(1) { it + 1 }
            .map { if (it == 1) name else "$name $it" }
            .first { candidate -> presets.none { it.name == candidate } }
}
