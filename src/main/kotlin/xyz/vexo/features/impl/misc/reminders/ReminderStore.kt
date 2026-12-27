package xyz.vexo.features.impl.misc.reminders

import xyz.vexo.Vexo
import xyz.vexo.utils.logError
import java.io.File

object ReminderStore {
    class Data(
        val custom: MutableList<CustomReminder> = mutableListOf(),
        val presetDueAt: MutableMap<TimerPreset, Long> = mutableMapOf(),
        val lastResetDay: MutableMap<DailyPreset, Long> = mutableMapOf(),
        var godPotionSeconds: Long = 0
    )

    private val file = File(Vexo.configDir, "reminders.json")

    val data: Data by lazy { load() }

    fun save() {
        try {
            file.writeText(Vexo.gson.toJson(data))
        } catch (e: Exception) {
            logError(e, this)
        }
    }

    private fun load(): Data {
        if (!file.exists()) return Data()
        return try {
            Vexo.gson.fromJson(file.readText(), Data::class.java) ?: Data()
        } catch (e: Exception) {
            logError(e, this)
            file.copyTo(File(Vexo.configDir, "reminders.broken.json"), overwrite = true)
            Data()
        }
    }
}
