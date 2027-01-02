package xyz.vexo.features.impl.mining.upgrades

import com.google.gson.reflect.TypeToken
import java.io.File
import xyz.vexo.Vexo
import xyz.vexo.utils.logError

/** @param time When it was marked (epoch millis). */
data class ObtainedUpgrade(val key: String = "", val time: Long = 0L)

/** Upgrades the user marked as obtained, oldest first. */
object ObtainedUpgrades {
    private val file = File(Vexo.configDir, "mining_upgrades_obtained.json")
    private val marked = load().toMutableList()

    val all: List<ObtainedUpgrade> get() = marked.toList()

    fun add(key: String) {
        marked += ObtainedUpgrade(key, System.currentTimeMillis())
        save()
    }

    fun remove(key: String) {
        marked.removeAll { it.key == key }
        save()
    }

    private fun load(): List<ObtainedUpgrade> = runCatching {
        val type = object : TypeToken<List<ObtainedUpgrade>>() {}.type
        val loaded: List<ObtainedUpgrade>? = if (file.exists()) Vexo.gson.fromJson(file.readText(), type) else null
        loaded.orEmpty()
    }.onFailure { logError(it, this) }.getOrDefault(emptyList())

    private fun save() {
        runCatching { file.writeText(Vexo.gson.toJson(marked)) }.onFailure { logError(it, this) }
    }
}
