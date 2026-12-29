package xyz.vexo.features.impl.misc.reminders

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

private val HYPIXEL_TIME: ZoneId = ZoneId.of("America/New_York")

enum class DailyPreset(val screenText: String, val message: String, private val zone: ZoneId) {
    FETCHUR("§e§lFETCHUR", "§eFetchur wants a new item.", HYPIXEL_TIME),
    COMMISSIONS("§2§lCOMMISSIONS", "§eYour daily commission bonus has reset.", HYPIXEL_TIME),
    HEAVY_PEARLS("§6§lHEAVY PEARLS", "§eThe Matriarch has new Heavy Pearls.", ZoneOffset.UTC);

    fun currentDay(): Long = LocalDate.now(zone).toEpochDay()
}

/** @param alertWhenLate Whether to still alert if the timer ran out while you were offline. */
enum class TimerPreset(
    val displayName: String,
    val screenText: String,
    val message: String,
    val alertWhenLate: Boolean = true
) {
    PUZZLER("Puzzler", "§d§lPUZZLER", "§eThe Puzzler has a new puzzle."),
    BOOSTER_COOKIE("Booster Cookie", "§6§lBOOSTER COOKIE EXPIRED", "§eYour §6Booster Cookie §eran out."),
    PEST_COOLDOWN("Pest Cooldown", "§2§lPESTS CAN SPAWN", "§eThe pest cooldown is over.", alertWhenLate = false),
    UBIKS_CUBE("Ubik's Cube", "§b§lUBIK'S CUBE READY", "§eYou can play Split or Steal again."),
    HIKER_HUNGRY("Hungry Hiker wants food", "§6§lHUNGRY HIKER", "§eThe Hungry Hiker in the Mushroom Gorge wants food again."),
    HIKER_LEAVES(
        "Hungry Hiker leaves",
        "§c§lHUNGRY HIKER LEFT",
        "§eThe Hungry Hiker left. Talk to the Friendly Hiker in 5 days to start over."
    )
}
