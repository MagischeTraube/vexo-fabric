package xyz.vexo.features.impl.chat.rules

import com.google.gson.JsonArray
import com.google.gson.JsonParser
import xyz.vexo.Vexo
import xyz.vexo.utils.logError
import java.io.File
import xyz.vexo.features.impl.chat.filter.FilterPatterns as Patterns

/** A group of messages the Chat Filter knows about. [settings] are the names of its Chat Filter settings. */
class BuiltInCategory(val settings: List<String>, val patterns: List<Regex> = emptyList()) {
    constructor(setting: String, patterns: List<Regex> = emptyList()) : this(listOf(setting), patterns)

    val name get() = settings.first()
}

object BuiltInRules {
    val categories = listOf(
        BuiltInCategory("Random Spam", Patterns.randomSpam),
        BuiltInCategory("Dungeon Spam", Patterns.dungeonSpam),
        BuiltInCategory("Sack Spam", Patterns.sacks),
        BuiltInCategory("Rare Drop Messages", Patterns.rareDrops),
        BuiltInCategory("Shard Drop Messages", Patterns.shardDrops),
        BuiltInCategory("Ring of Love Messages", Patterns.ringOfLove),
        BuiltInCategory("Ted Kernel Message", Patterns.tedKernel),
        BuiltInCategory("Safari Messages", Patterns.safari),
        BuiltInCategory("Kuudra Elle Messages", Patterns.kuudraElle),
        BuiltInCategory("Separator Lines", Patterns.separatorNoise),
        BuiltInCategory("Repeated Call Reminders", Patterns.ringReminders),
        BuiltInCategory("Bazaar Messages", Patterns.bazaar),
        BuiltInCategory(listOf("Autopet Messages", "Autopet Format")),
        BuiltInCategory(listOf("Pickaxe Cooldown Messages", "Pickaxe Cooldown Format")),
        BuiltInCategory(listOf("Loot Share Messages", "Loot Share Format")),
        BuiltInCategory(listOf("Capture Messages", "Capture Format")),
        BuiltInCategory(listOf("Torrhus Messages", "Torrhus Format"), Patterns.torrhusNoise),
        BuiltInCategory(listOf("Hoppity Messages", "Hoppity Format", "Hoppity Duplicate Format")),
        BuiltInCategory(listOf("Stash Messages", "Stash Format"), Patterns.stashNoise)
    )

    private val file = File(Vexo.configDir, "chatfilter_disabled.json")
    private val disabled: MutableSet<String> by lazy { load() }

    fun isOff(pattern: Regex) = pattern.pattern in disabled

    fun setOff(pattern: Regex, off: Boolean) {
        if (off) disabled += pattern.pattern else disabled -= pattern.pattern
        save()
    }

    /** A built-in pattern as readable text, with `*` for the parts that change. */
    fun readable(pattern: Regex): String = pattern.pattern
        .removePrefix("^")
        .removeSuffix("$")
        .replace(Regex("""\(\?![^)]*\)"""), "")
        .replace(Regex("""\((.*?)\)\{2,}"""), "$1$1")
        .replace(Regex("""(?<!\\)\((?:[^()\\]|\\.)*\)\??"""), "*")
        .replace(Regex("""(?<!\\)(?:\[[^\]]*]|\\[dws]|\.)[+*]"""), "*")
        .replace(" +.", "")
        .replace(Regex("""\\(.)"""), "$1")
        .replace(Regex("""\*+"""), "*")

    private fun save() {
        try {
            val array = JsonArray()
            disabled.forEach(array::add)
            file.writeText(Vexo.gson.toJson(array))
        } catch (e: Exception) {
            logError(e, this)
        }
    }

    private fun load(): MutableSet<String> {
        if (!file.exists()) return mutableSetOf()
        return try {
            JsonParser.parseString(file.readText()).asJsonArray.map { it.asString }.toMutableSet()
        } catch (e: Exception) {
            logError(e, this)
            file.copyTo(File("${file.path}.bak"), overwrite = true)
            mutableSetOf()
        }
    }
}
