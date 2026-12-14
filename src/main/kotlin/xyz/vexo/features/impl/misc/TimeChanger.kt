package xyz.vexo.features.impl.misc

import xyz.vexo.config.impl.SelectorOption
import xyz.vexo.config.impl.SelectorSetting
import xyz.vexo.config.impl.SliderSetting
import xyz.vexo.features.Module

object TimeChanger : Module(
    name = "Time Changer",
    description = "Change the ingame time",
    toggled = false
) {
    private enum class TimePreset(
        override val displayName: String,
        val ticks: Long?
    ) : SelectorOption {
        CUSTOM("Custom", null),
        SUNRISE("Sunrise", 0L),
        DAY("Day", 1000L),
        NOON("Noon", 6000L),
        SUNSET("Sunset", 12000L),
        NIGHT("Night", 13000L),
        MIDNIGHT("Midnight", 18000L)
    }

    private val preset by SelectorSetting(
        "Preset",
        "Time of day",
        default = TimePreset.CUSTOM
    )

    val customTicks by SliderSetting(
        "Custom Ticks",
        "0–24000",
        12000.0,
        0.0,
        24000.0,
        1.0
    ).dependsOn { preset == TimePreset.CUSTOM }

    fun getTicks(): Long {
        return preset.ticks ?: customTicks.toLong()
    }
}
