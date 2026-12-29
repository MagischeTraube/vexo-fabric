package xyz.vexo.features.impl.chat

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.components.ChatComponent
import net.minecraft.network.chat.Component
import xyz.vexo.Vexo
import xyz.vexo.config.impl.BooleanSetting
import xyz.vexo.config.impl.SelectorOption
import xyz.vexo.config.impl.SelectorSetting
import xyz.vexo.config.impl.SliderSetting
import xyz.vexo.features.Module
import xyz.vexo.mixin.ChatComponentAccessor
import xyz.vexo.utils.logError
import xyz.vexo.utils.removeFormatting
import java.io.File

/** Stacks repeated chat messages into one line with a counter. */
object ChatStacking : Module(
    name = "Chat Stacking",
    description = "Stacks repeated chat messages into a single line with a counter",
    toggled = false
) {
    private const val MODE_INDEFINITELY = "Indefinitely"
    private const val MODE_SESSION = "This Session"
    private const val MODE_TIME = "Based on Time"
    private const val MODE_MESSAGES = "Based on Messages"

    private enum class StackMode(
        override val displayName: String
    ): SelectorOption {
        INDEFINITELY("Indefinitely"),
        SESSION("This Session"),
        TIME("Based on Time"),
        MESSAGES("Based on Messages")
    }

    private val stackMode by SelectorSetting(
        name = "Stack Mode",
        description = "When a repeated message should still be stacked onto the previous one",
        default = StackMode.SESSION
    )

    private val timeWindow by SliderSetting(
        name = "Time Window (min)",
        description = "Only stack if the same message came within this many minutes",
        default = 5.0,
        min = 1.0,
        max = 60.0,
        increment = 1.0
    ).apply { dependsOn { stackMode == StackMode.TIME } }

    private val messageWindow by SliderSetting(
        name = "Message Window",
        description = "Only stack if the same message came within this many messages",
        default = 100.0,
        min = 10.0,
        max = 1000.0,
        increment = 10.0
    ).apply { dependsOn { stackMode == StackMode.MESSAGES } }

    private val showCounter by BooleanSetting(
        name = "Show Counter",
        description = "Appends how often the message was repeated",
        default = true
    )

    private enum class CounterBrackets(
        override val displayName: String
    ): SelectorOption {
        ROUND("Round (x2)"),
        SQUARE("Square [x2]"),
        NONE("None x2")
    }

    private val brackets by SelectorSetting(
        name = "Counter Brackets",
        description = "How the counter is wrapped",
        default = CounterBrackets.ROUND
    ).apply {
        dependsOn { showCounter }
    }


    private class Stack(val count: Int, val time: Long, val index: Long, val display: Component?)

    private const val MAX_TRACKED = 2000

    private val stacks = object : LinkedHashMap<String, Stack>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Stack>) = size > MAX_TRACKED
    }

    private var messageCounter = 0L

    private val file = File(Vexo.configDir, "chatstacks.json")
    private val separatorRegex = Regex("""^[-=_▬━─▃▀▄\s]+$""")
    private val stackSuffixRegex = Regex(""" (?:\(x\d+\)|\[x\d+]|x\d+)$""")

    fun withoutStackCounter(message: String) = message.trim().replace(stackSuffixRegex, "")

    init {
        ClientLifecycleEvents.CLIENT_STARTED.register { load() }
        ClientLifecycleEvents.CLIENT_STOPPING.register { save() }
    }

    @JvmStatic
    fun compact(chat: ChatComponent, message: Component): Component {
        if (!enabled) return message
        messageCounter++

        val key = message.string.removeFormatting().trim()
        if (key.isEmpty() || separatorRegex.matches(key)) return message

        val accessor = chat as ChatComponentAccessor
        val now = System.currentTimeMillis()
        val previous = stacks[key]

        val count = if (previous != null && isWithinWindow(previous, now)) {
            removePrevious(accessor, previous, key)
            previous.count + 1
        } else 1

        val display = if (count > 1 && showCounter) {
            Component.empty().append(message).append(Component.literal(" ${counterText(count)}").withStyle(ChatFormatting.GRAY))
        } else message

        stacks[key] = Stack(count, now, messageCounter, display)
        return display
    }

    private fun counterText(count: Int) = when (brackets) {
        CounterBrackets.SQUARE -> "[x$count]"
        CounterBrackets.NONE -> "x$count"
        CounterBrackets.ROUND -> "(x$count)"
    }

    private fun isWithinWindow(stack: Stack, now: Long): Boolean = when (stackMode) {
        StackMode.TIME -> now - stack.time <= timeWindow.toLong() * 60_000L
        StackMode.MESSAGES -> messageCounter - stack.index <= messageWindow.toLong()
        else -> true
    }

    private fun removePrevious(accessor: ChatComponentAccessor, stack: Stack, key: String) {
        val all = accessor.vexoAllMessages()
        val index = stack.display?.let { ref -> all.indexOfFirst { it.content() === ref } }?.takeIf { it >= 0 }
            ?: all.indexOfFirst { it.content().string.removeFormatting().trim().replace(stackSuffixRegex, "") == key }
        if (index < 0) return

        ChatScroll.removeLines(accessor, all.removeAt(index))
    }

    @JvmStatic
    fun onDisconnect() {
        if (stackMode == StackMode.SESSION) stacks.clear()
        save()
    }

    private fun save() {
        try {
            val array = JsonArray()
            stacks.forEach { (key, stack) ->
                array.add(JsonObject().apply {
                    addProperty("key", key)
                    addProperty("count", stack.count)
                    addProperty("time", stack.time)
                    addProperty("index", stack.index)
                })
            }
            val root = JsonObject().apply {
                addProperty("counter", messageCounter)
                add("stacks", array)
            }
            file.writeText(Vexo.gson.toJson(root))
        } catch (e: Exception) {
            logError(e, this)
        }
    }

    private fun load() {
        try {
            if (!file.exists()) return
            val root = JsonParser.parseString(file.readText()).asJsonObject
            messageCounter = root.get("counter")?.asLong ?: 0L
            if (stackMode == StackMode.SESSION) return

            root.getAsJsonArray("stacks")?.forEach { element ->
                val obj = element.asJsonObject
                stacks[obj.get("key").asString] = Stack(
                    count = obj.get("count").asInt,
                    time = obj.get("time").asLong,
                    index = obj.get("index").asLong,
                    display = null
                )
            }
        } catch (e: Exception) {
            logError(e, this)
        }
    }
}