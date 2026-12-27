package xyz.vexo.features.impl.misc.recipe

import com.google.gson.reflect.TypeToken
import java.io.File
import xyz.vexo.Vexo
import xyz.vexo.utils.logError

object RecipeSearchHistory {
    private const val MAX_ENTRIES = 5
    private val file = File(Vexo.configDir, "recipe_history.json")
    private val searches = load().toMutableList()

    val entries: List<String> get() = searches

    fun add(search: String) {
        val clean = search.trim()
        if (clean.isEmpty()) return
        searches.remove(clean)
        searches.add(0, clean)
        if (searches.size > MAX_ENTRIES) searches.removeLast()
        save()
    }

    private fun load(): List<String> = try {
        val type = object : TypeToken<List<String>>() {}.type
        val loaded: List<String>? = if (file.exists()) Vexo.gson.fromJson(file.readText(), type) else null
        loaded.orEmpty().filter { it.isNotBlank() }.take(MAX_ENTRIES)
    } catch (e: Exception) {
        logError(e, this)
        emptyList()
    }

    private fun save() {
        try {
            file.writeText(Vexo.gson.toJson(searches))
        } catch (e: Exception) {
            logError(e, this)
        }
    }
}
