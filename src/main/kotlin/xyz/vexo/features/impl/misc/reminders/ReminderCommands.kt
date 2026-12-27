package xyz.vexo.features.impl.misc.reminders

import xyz.vexo.features.impl.misc.reminders.CustomReminder.Type
import xyz.vexo.utils.formatDuration
import xyz.vexo.utils.modClickableMessage
import xyz.vexo.utils.modMessage
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

object ReminderCommands {
    private const val TEXT_SEPARATOR = " -> "
    private val timeFormat = DateTimeFormatter.ofPattern("H:mm")
    private val reminders get() = ReminderStore.data.custom

    fun addOnce(input: String) {
        val (seconds, text) = parseDurationAndText(input) ?: return usage("in 45m Check the Forge")
        add(CustomReminder(Type.ONCE, text, seconds, dueAt = System.currentTimeMillis() + seconds * 1000))
    }

    fun addRepeating(input: String) {
        val (seconds, text) = parseDurationAndText(input) ?: return usage("every 2h Drink water")
        add(CustomReminder(Type.REPEATING, text, seconds).apply { scheduleNext() })
    }

    fun addDaily(input: String) {
        val (timeInput, text) = splitFirstWord(input) ?: return usage("daily 18:00 Do dailies")
        val time = try {
            LocalTime.parse(timeInput, timeFormat)
        } catch (_: DateTimeParseException) {
            return usage("daily 18:00 Do dailies")
        }
        add(CustomReminder(Type.DAILY, text, dailyTime = time.toString()).apply { scheduleNext() })
    }

    fun addChat(input: String) {
        val example = "chat 10m You used * -> Use it again"
        val (durationInput, rest) = splitFirstWord(input) ?: return usage(example)
        val seconds = parseDurationSeconds(durationInput) ?: return usage(example)
        val trigger = rest.substringBefore(TEXT_SEPARATOR, "").trim()
        val text = rest.substringAfter(TEXT_SEPARATOR, "").trim()
        if (trigger.isEmpty() || text.isEmpty()) return usage(example)
        add(CustomReminder(Type.CHAT, text, seconds, trigger = trigger))
    }

    fun remove(number: Int) {
        if (number !in 1..reminders.size) return modMessage("§cNo reminder #$number.")
        val removed = reminders.removeAt(number - 1)
        ReminderStore.save()
        modMessage("§aRemoved reminder: §7${removed.text}")
    }

    fun startUbiksCube() {
        Reminders.startTimer(TimerPreset.UBIKS_CUBE, Reminders.UBIKS_CUBE_SECONDS)
        modMessage("§aUbik's Cube timer started.")
        warnIfDisabled()
    }

    fun printList() {
        printRunningPresets()
        if (reminders.isEmpty()) {
            modMessage("§7No custom reminders yet. Add one with:")
        } else {
            modMessage("§fYour reminders §7(click one to remove it):")
            reminders.forEachIndexed { index, reminder ->
                val left = reminder.dueAt?.let { " §ein ${timeLeft(it)}" }.orEmpty()
                modClickableMessage(
                    "§7#${index + 1} §f${reminder.text} §7(${reminder.describe()})$left",
                    "/vexo reminder remove ${index + 1}", prefix = "  "
                )
            }
            modMessage("§7Add more with:")
        }
        listOf(
            "in 45m Check the Forge",
            "every 2h Drink water",
            "daily 18:00 Do dailies",
            "chat 10m You used * -> Use it again"
        ).forEach { modMessage("§f/vexo reminder $it", prefix = "    ") }
    }

    private fun printRunningPresets() {
        val data = ReminderStore.data
        val lines = data.presetDueAt.map { (preset, dueAt) -> "§f${preset.displayName}: §e${timeLeft(dueAt)}" } +
            listOfNotNull(data.godPotionSeconds.takeIf { it > 0 }?.let { "§fGod Potion: §e${formatDuration(it)}" })
        if (lines.isEmpty()) return
        modMessage("§fRunning timers:")
        lines.forEach { modMessage(it, prefix = "  ") }
    }

    private fun add(reminder: CustomReminder) {
        reminders += reminder
        ReminderStore.save()
        modMessage("§aAdded reminder §7#${reminders.size}§a: §f${reminder.text} §7(${reminder.describe()})")
        warnIfDisabled()
    }

    private fun warnIfDisabled() {
        if (!Reminders.enabled) modMessage("§eEnable the Reminders module to be reminded.")
    }

    private fun parseDurationAndText(input: String): Pair<Long, String>? {
        val (duration, text) = splitFirstWord(input) ?: return null
        val seconds = parseDurationSeconds(duration)?.takeIf { it > 0 } ?: return null
        return seconds to text
    }

    private fun splitFirstWord(input: String): Pair<String, String>? {
        val parts = input.trim().split(" ", limit = 2)
        val rest = parts.getOrNull(1)?.trim().orEmpty()
        return if (rest.isEmpty()) null else parts[0] to rest
    }

    private fun usage(example: String) = modMessage("§cExample: /vexo reminder $example")

    private fun timeLeft(dueAt: Long): String =
        formatDuration(((dueAt - System.currentTimeMillis()) / 1000).coerceAtLeast(0))
}
