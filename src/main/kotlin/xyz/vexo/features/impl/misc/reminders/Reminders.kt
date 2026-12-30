package xyz.vexo.features.impl.misc.reminders

import net.minecraft.sounds.SoundEvents
import xyz.vexo.Vexo.mc
import xyz.vexo.config.impl.BooleanSetting
import xyz.vexo.config.impl.ButtonSetting
import xyz.vexo.config.impl.HudSetting
import xyz.vexo.config.impl.SliderSetting
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ChatMessageEvent
import xyz.vexo.events.impl.ClientTickEvent
import xyz.vexo.events.impl.ServerLeaveEvent
import xyz.vexo.features.Module
import xyz.vexo.utils.Location
import xyz.vexo.utils.LocationUtils
import xyz.vexo.utils.formatDuration
import xyz.vexo.utils.modMessage

object Reminders : Module(
    name = "Reminders",
    description = "Reminds you of daily resets, cooldowns and buffs. Add your own with /vexo reminder",
    toggled = false
) {
    const val UBIKS_CUBE_SECONDS = 2 * 60 * 60L
    private const val PUZZLER_SECONDS = 24 * 60 * 60L
    private const val COOKIE_SECONDS = 4 * 24 * 60 * 60L
    private const val HIKER_HUNGRY_SECONDS = 12 * 60 * 60L
    private const val HIKER_LEAVES_SECONDS = 48 * 60 * 60L
    private const val MAX_GOD_POTION_SECONDS = 192 * 60 * 60L

    private const val CHECK_INTERVAL_TICKS = 20
    private const val SCREEN_TICKS = 60
    private const val LATE_AFTER_MS = 30_000L
    private const val GOD_POTION_SAVE_INTERVAL_SECONDS = 60L

    private val puzzlerRegex = Regex("""^Puzzler gave you .+ for solving the puzzle!""")
    private val cookieRegex = Regex("""^You consumed a Booster Cookie!""")
    private val pestRegex = Regex("""^(?:GROSS|EWW|YUCK)! .*Pests? (?:has|have) (?:appeared|spawned) in Plot""")
    private val ubikRegex = Regex("""^SPLIT! You need to wait (.+) before you can play again""")
    private val godPotionRegex = Regex("""^(?:SIP|GULP|SLURP|CHUGALUG)! The God Potion grants you powers for (.+)!""")
    private const val HIKER_FED = "[NPC] Hungry Hiker: This should fill me up"
    private const val HIKER_RESCUED = "[NPC] Hungry Hiker: I think I see Jake"
    private const val EFFECTS_CLEARED = "You cleared all of your active effects!"

    private val hud by HudSetting(name = "Move HUD", defaultText = "§6§lHEAVY PEARLS").dependsOn { onScreen }

    private val customButton = ButtonSetting("Custom Reminders", "Lists your reminders and how to add one", "List") {
        ReminderCommands.printList()
    }

    private val fetchur by BooleanSetting("Fetchur", "Remind when Fetchur wants a new item (midnight ET)")
    private val commissions by BooleanSetting("Daily Commissions", "Remind when the daily commission bonus resets (midnight ET)")
    private val heavyPearls by BooleanSetting("Heavy Pearls", "Remind when the Matriarch has new Heavy Pearls (midnight UTC)")
    private val puzzler by BooleanSetting("Puzzler", "Remind 24h after you solved the puzzle")
    private val ubiksCube by BooleanSetting(
        "Ubik's Cube",
        "Remind when you can play Split or Steal again. Start it with /vexo reminder ubik or by trying to play on cooldown"
    )

    private val hungryHiker by BooleanSetting(
        "Hungry Hiker", "Remind 12h after you fed the Hungry Hiker, and before he leaves 48h after it"
    )
    private val hikerWarning by SliderSetting(
        "Hungry Hiker Warning (h)", "Hours before he leaves to warn you. 0 = only when he left", 12.0, 0.0, 36.0, 1.0
    ).dependsOn { hungryHiker }

    private val pestCooldown by BooleanSetting("Pest Cooldown", "Remind when pests can spawn again")
    private val pestSeconds by SliderSetting(
        "Pest Cooldown (s)", "Your pest cooldown, 300 without any reductions", 300.0, 70.0, 1200.0, 1.0
    ).dependsOn { pestCooldown }

    private val boosterCookie by BooleanSetting("Booster Cookie", "Remind when your Booster Cookie runs out")
    private val cookieWarning by SliderSetting(
        "Booster Cookie Warning (h)", "Hours before the end to warn you. 0 = only at the end", 6.0, 0.0, 48.0, 1.0
    ).dependsOn { boosterCookie }

    private val godPotion by BooleanSetting("God Potion", "Remind when your God Potion runs out")
    private val godPotionWarning by SliderSetting(
        "God Potion Warning (min)", "Minutes before the end to warn you. 0 = only at the end", 30.0, 0.0, 120.0, 1.0
    ).dependsOn { godPotion }

    private val playSound by BooleanSetting("Sound", "Play a sound with every reminder", true)
    private val onScreen by BooleanSetting("On Screen", "Show the reminders on screen, not only in chat", true)

    private class Alert(val screenText: String, val message: String)

    private val data get() = ReminderStore.data
    private var ticks = 0
    private var lastGodPotionCheck = 0L
    private var cookieWarned = false
    private var godPotionWarned = false
    private var hikerWarned = false

    override fun onDisable() {
        super.onDisable()
        hud.visible = false
        ReminderStore.save()
    }

    @EventHandler
    fun onServerLeave(event: ServerLeaveEvent) = ReminderStore.save()

    fun startTimer(preset: TimerPreset, seconds: Long) {
        data.presetDueAt[preset] = System.currentTimeMillis() + seconds * 1000
        ReminderStore.save()
    }

    @EventHandler
    fun onChat(event: ChatMessageEvent) {
        val message = event.unformattedMessage.trim()
        startPresetFrom(message)

        val triggered = data.custom.filter { it.startIfTriggered(message) }
        if (triggered.isNotEmpty()) ReminderStore.save()
    }

    private fun startPresetFrom(message: String) {
        when {
            puzzlerRegex.containsMatchIn(message) -> startTimer(TimerPreset.PUZZLER, PUZZLER_SECONDS)
            pestRegex.containsMatchIn(message) -> startTimer(TimerPreset.PEST_COOLDOWN, pestSeconds.toLong())
            cookieRegex.containsMatchIn(message) -> extendCookie()
            message.startsWith(HIKER_FED) -> startHikerTimers()
            message.startsWith(HIKER_RESCUED) -> stopHikerTimers()
            message == EFFECTS_CLEARED -> data.godPotionSeconds = 0
            else -> {
                ubikRegex.find(message)?.let { match ->
                    readDurationSeconds(match.groupValues[1])?.let { startTimer(TimerPreset.UBIKS_CUBE, it) }
                }
                godPotionRegex.find(message)?.let { match ->
                    readDurationSeconds(match.groupValues[1])?.let(::extendGodPotion)
                }
            }
        }
    }

    private fun startHikerTimers() {
        startTimer(TimerPreset.HIKER_HUNGRY, HIKER_HUNGRY_SECONDS)
        startTimer(TimerPreset.HIKER_LEAVES, HIKER_LEAVES_SECONDS)
        hikerWarned = false
    }

    private fun stopHikerTimers() {
        data.presetDueAt -= setOf(TimerPreset.HIKER_HUNGRY, TimerPreset.HIKER_LEAVES)
        ReminderStore.save()
    }

    private fun extendCookie() {
        val now = System.currentTimeMillis()
        val secondsLeft = ((data.presetDueAt[TimerPreset.BOOSTER_COOKIE] ?: now) - now).coerceAtLeast(0) / 1000
        startTimer(TimerPreset.BOOSTER_COOKIE, secondsLeft + COOKIE_SECONDS)
        cookieWarned = false
    }

    private fun extendGodPotion(seconds: Long) {
        data.godPotionSeconds = (data.godPotionSeconds + seconds).coerceAtMost(MAX_GOD_POTION_SECONDS)
        godPotionWarned = false
        ReminderStore.save()
    }

    @EventHandler
    fun onClientTick(event: ClientTickEvent) {
        if (++ticks < CHECK_INTERVAL_TICKS) return
        ticks = 0
        if (mc.player == null) return

        val alerts = dailyAlerts() + timerAlerts() + customAlerts()
        if (alerts.isNotEmpty()) ReminderStore.save()
        show(alerts + listOfNotNull(cookieWarningAlert(), hikerWarningAlert(), godPotionAlert()))
    }

    private fun dailyAlerts(): List<Alert> = DailyPreset.entries.mapNotNull { preset ->
        val today = preset.currentDay()
        val lastSeen = data.lastResetDay.put(preset, today)
        if (lastSeen == null || lastSeen == today || !isEnabled(preset)) null
        else Alert(preset.screenText, preset.message)
    }

    private fun timerAlerts(): List<Alert> {
        val now = System.currentTimeMillis()
        val finished = data.presetDueAt.filterValues { it <= now }
        data.presetDueAt -= finished.keys
        return finished
            .filterKeys { it != TimerPreset.HIKER_HUNGRY || TimerPreset.HIKER_LEAVES !in finished }
            .filter { (preset, dueAt) -> isEnabled(preset) && (preset.alertWhenLate || now - dueAt < LATE_AFTER_MS) }
            .map { (preset, _) -> Alert(preset.screenText, preset.message) }
    }

    private fun customAlerts(): List<Alert> {
        val now = System.currentTimeMillis()
        val due = data.custom.filter { reminder -> reminder.dueAt?.let { it <= now } == true }
        due.forEach { it.scheduleNext(now) }
        data.custom.removeAll { it in due && it.type == CustomReminder.Type.ONCE }
        return due.map { Alert("§e§l${it.text}", "§eReminder: §f${it.text}") }
    }

    private fun cookieWarningAlert(): Alert? {
        val dueAt = data.presetDueAt[TimerPreset.BOOSTER_COOKIE] ?: return null
        val secondsLeft = (dueAt - System.currentTimeMillis()) / 1000
        if (!boosterCookie || cookieWarned || cookieWarning == 0.0 || secondsLeft > cookieWarning * 3600) return null
        cookieWarned = true
        return Alert(
            "§6§lBOOSTER COOKIE ENDING",
            "§eYour §6Booster Cookie §eruns out in §f${formatDuration(secondsLeft)}§e."
        )
    }

    private fun hikerWarningAlert(): Alert? {
        val dueAt = data.presetDueAt[TimerPreset.HIKER_LEAVES] ?: return null
        val secondsLeft = (dueAt - System.currentTimeMillis()) / 1000
        if (!hungryHiker || hikerWarned || hikerWarning == 0.0 || secondsLeft > hikerWarning * 3600) return null
        hikerWarned = true
        return Alert(
            "§c§lFEED THE HUNGRY HIKER",
            "§eThe Hungry Hiker leaves in §f${formatDuration(secondsLeft)}§e if you don't feed him."
        )
    }

    private fun godPotionAlert(): Alert? {
        val now = System.currentTimeMillis()
        val elapsed = ((now - lastGodPotionCheck + 500) / 1000).coerceIn(0, 5)
        lastGodPotionCheck = now
        if (data.godPotionSeconds <= 0 || isGodPotionPaused()) return null

        val previous = data.godPotionSeconds
        val left = (previous - elapsed).coerceAtLeast(0)
        data.godPotionSeconds = left
        val crossedSaveInterval = previous / GOD_POTION_SAVE_INTERVAL_SECONDS != left / GOD_POTION_SAVE_INTERVAL_SECONDS
        if (left == 0L || crossedSaveInterval) ReminderStore.save()

        if (!godPotion) return null
        if (left == 0L) return Alert("§c§lGOD POTION EXPIRED", "§eYour §cGod Potion §eran out.")
        if (godPotionWarned || left > godPotionWarning * 60) return null
        godPotionWarned = true
        return Alert("§c§lGOD POTION ENDING", "§eYour §cGod Potion §eruns out in §f${formatDuration(left)}§e.")
    }

    private fun isGodPotionPaused(): Boolean =
        !LocationUtils.isLocationKnown || LocationUtils.isIn(Location.PrivateIsland, Location.Dungeon)

    private fun isEnabled(preset: DailyPreset): Boolean = when (preset) {
        DailyPreset.FETCHUR -> fetchur
        DailyPreset.COMMISSIONS -> commissions
        DailyPreset.HEAVY_PEARLS -> heavyPearls
    }

    private fun isEnabled(preset: TimerPreset): Boolean = when (preset) {
        TimerPreset.PUZZLER -> puzzler
        TimerPreset.BOOSTER_COOKIE -> boosterCookie
        TimerPreset.PEST_COOLDOWN -> pestCooldown
        TimerPreset.UBIKS_CUBE -> ubiksCube
        TimerPreset.HIKER_HUNGRY, TimerPreset.HIKER_LEAVES -> hungryHiker
    }

    private fun show(alerts: List<Alert>) {
        if (alerts.isEmpty()) return
        alerts.forEach { modMessage(it.message) }
        if (playSound) mc.player?.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 1f, 1f)
        if (onScreen) {
            hud.text = alerts.joinToString(" §7+ ") { it.screenText }
            hud.showForXServerTicks(SCREEN_TICKS)
        }
    }
}
