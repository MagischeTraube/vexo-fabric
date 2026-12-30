package xyz.vexo.clickgui

import com.google.gson.JsonObject
import xyz.vexo.Vexo
import xyz.vexo.utils.ChromaColor
import xyz.vexo.utils.Loadable
import xyz.vexo.utils.logError
import java.awt.Color
import java.io.File

object GuiPrefs: Loadable {
    private val file = File(Vexo.configDir, "gui.json")

    // Effect toggles
    var animations: Boolean = true
    var blurGlass: Boolean = true
    var glow: Boolean = true
    var tooltips: Boolean = true

    var highlightRows: Boolean = false

    /**
     * Accent / brand color used across the GUI.
     * Defaults to the Vexo indigo.
     */
    var accent = ChromaColor(Color(99, 102, 241))
    val accentColor: Color get() = accent.current

    /**
     * Window size level 1..5 (3 = default).
     */
    var scale: Int = 3
        set(value) {
            field = value.coerceIn(1, 5)
        }

    /** Size level 1..5 (3 = default) of the text and controls inside the ClickGui window. */
    var featureScale: Int = 3
        set(value) {
            field = value.coerceIn(1, 5)
        }

    /** The HUD editor snaps to a uniform grid instead of to edges and other HUDs. */
    var hudGrid: Boolean = false

    val favorites: MutableSet<String> = linkedSetOf()

    fun isFavorite(name: String): Boolean = name in favorites

    fun toggleFavorite(name: String) {
        if (!favorites.add(name)) favorites.remove(name)
        save()
    }

    fun sizeMultiplier(level: Int = scale): Float = when (level) {
        1 -> 0.9f
        2 -> 1.05f
        3 -> 1.2f
        4 -> 1.4f
        else -> 1.65f
    }

    /** Largest share of the game window the GUI may cover, so [scale] also matters in small windows. */
    fun maxWindowShare(level: Int = scale): Float = when (level) {
        1 -> 0.7f
        2 -> 0.77f
        3 -> 0.84f
        4 -> 0.9f
        else -> 0.96f
    }

    fun featureSizeMultiplier(): Float = when (featureScale) {
        1 -> 0.8f
        2 -> 0.9f
        3 -> 1.0f
        4 -> 1.1f
        else -> 1.2f
    }

    override fun load() {
        try {
            if (!file.exists()) return
            val root = Vexo.gson.fromJson(file.readText(), JsonObject::class.java) ?: return
            root.get("animations")?.let { animations = it.asBoolean }
            root.get("blurGlass")?.let { blurGlass = it.asBoolean }
            root.get("glow")?.let { glow = it.asBoolean }
            root.get("tooltips")?.let { tooltips = it.asBoolean }
            root.get("highlightRows")?.let { highlightRows = it.asBoolean }
            root.get("hudGrid")?.let { hudGrid = it.asBoolean }
            root.get("scale")?.let { scale = it.asInt }
            root.get("featureScale")?.let { featureScale = it.asInt }
            root.getAsJsonObject("accent")?.let { c ->
                val base = Color(
                    c.get("r")?.asInt ?: 99,
                    c.get("g")?.asInt ?: 102,
                    c.get("b")?.asInt ?: 241
                )
                accent = ChromaColor(base, c.get("chroma")?.asBoolean == true)
            }
            root.getAsJsonArray("favorites")?.forEach { favorites.add(it.asString) }
        } catch (e: Exception) {
            logError(e, this)
        }
    }

    fun save() {
        try {
            val root = JsonObject()
            root.addProperty("animations", animations)
            root.addProperty("blurGlass", blurGlass)
            root.addProperty("glow", glow)
            root.addProperty("tooltips", tooltips)
            root.addProperty("highlightRows", highlightRows)
            root.addProperty("hudGrid", hudGrid)
            root.addProperty("scale", scale)
            root.addProperty("featureScale", featureScale)
            JsonObject().apply {
                addProperty("r", accent.base.red)
                addProperty("g", accent.base.green)
                addProperty("b", accent.base.blue)
                addProperty("chroma", accent.chroma)
                root.add("accent", this)
            }
            com.google.gson.JsonArray().apply {
                favorites.forEach { add(it) }
                root.add("favorites", this)
            }
            file.writeText(Vexo.gson.toJson(root))
        } catch (e: Exception) {
            logError(e, this)
        }
    }
}
