package xyz.vexo.features.impl.mining

import java.awt.Color
import net.minecraft.world.phys.Vec3
import xyz.vexo.Vexo.mc
import xyz.vexo.config.SettingCategory
import xyz.vexo.config.impl.BooleanSetting
import xyz.vexo.config.impl.ColorSetting
import xyz.vexo.config.impl.HudSetting
import xyz.vexo.config.impl.SelectorOption
import xyz.vexo.config.impl.SelectorSetting
import xyz.vexo.config.impl.SliderSetting
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ChatMessageEvent
import xyz.vexo.events.impl.HudRenderEvent
import xyz.vexo.features.Module
import xyz.vexo.utils.CommissionUtils
import xyz.vexo.utils.DwarvenEvent
import xyz.vexo.utils.DwarvenEventTracker
import xyz.vexo.utils.Location
import xyz.vexo.utils.LocationUtils
import xyz.vexo.utils.formatDuration
import xyz.vexo.utils.renderWorldText

object CommissionWaypoints : Module(
    name = "Commission Waypoints",
    description = "Shows where to go for your Dwarven Mines commissions, to Fallen Stars and Raffles, and an Emissary " +
        "once a commission is completed"
) {
    private enum class EmissaryMode(override val displayName: String) : SelectorOption {
        NEAREST("Nearest"),
        ALL("All")
    }

    private enum class CommissionArea(val displayName: String, val commissionKeyword: String, val position: Vec3) {
        LAVA_SPRINGS("Lava Springs", "Lava Springs", Vec3(60.5, 198.0, -14.5)),
        CLIFFSIDE_VEINS("Cliffside Veins", "Cliffside Veins", Vec3(40.5, 129.0, 40.5)),
        RAMPARTS_QUARRY("Rampart's Quarry", "Rampart's Quarry", Vec3(-99.5, 151.0, -19.5)),
        UPPER_MINES("Upper Mines", "Upper Mines", Vec3(-129.5, 175.0, -49.5)),
        ROYAL_MINES("Royal Mines", "Royal Mines", Vec3(130.5, 155.0, 30.5)),
        GREAT_ICE_WALL("Great Ice Wall", "Glacite Walker", Vec3(0.5, 129.0, 150.5)),
        GOBLIN_BURROWS("Goblin Burrows", "Goblin Slayer", Vec3(-135.5, 145.0, 120.5)),
        TREASURE_HOARDERS("Treasure Hoarders", "Treasure Hoarder", Vec3(-113.5, 207.0, -54.5))
    }

    private enum class Emissary(val displayName: String, val position: Vec3, val inGlaciteArea: Boolean = false) {
        CARLTON("Carlton", Vec3(-72.5, 153.0, -10.5)),
        CEANNA("Ceanna", Vec3(42.5, 134.5, 22.5)),
        WILSON("Wilson", Vec3(171.5, 150.0, 31.5)),
        LILITH("Lilith", Vec3(58.5, 198.0, -8.5)),
        FRAISER("Fraiser", Vec3(-132.5, 174.0, -50.5)),
        ELIZA("Eliza", Vec3(-37.5, 200.0, -131.5)),
        BRAUM("Braum", Vec3(89.5, 198.0, -92.5)),
        LISSANDRA("Lissandra", Vec3(2.5, 121.0, 237.5), inGlaciteArea = true)
    }

    private val eventAreaPositions = mapOf(
        "Lava Springs" to CommissionArea.LAVA_SPRINGS.position,
        "Cliffside Veins" to CommissionArea.CLIFFSIDE_VEINS.position,
        "Rampart's Quarry" to CommissionArea.RAMPARTS_QUARRY.position,
        "Upper Mines" to CommissionArea.UPPER_MINES.position,
        "Royal Mines" to CommissionArea.ROYAL_MINES.position,
        "Great Ice Wall" to CommissionArea.GREAT_ICE_WALL.position,
        "Goblin Burrows" to CommissionArea.GOBLIN_BURROWS.position,
        "Far Reserve" to Vec3(-140.5, 152.0, 89.5),
        "Royal Palace" to Vec3(99.5, 197.0, 181.5),
        "Divan's Gateway" to Vec3(0.5, 129.0, 100.5)
    )

    private val fallenStarCommissions = listOf("Star Sentry")
    private val raffleCommissions = listOf("Raffle", "First Event")

    private const val RAFFLE_CLOSING = "RAFFLE CLOSING!"
    private const val RAFFLE_ALERT_TEXT = "§6§lRAFFLE CLOSING IN 10s"
    private const val RAFFLE_ALERT_TICKS = 100

    private const val LINE_HEIGHT = 10f
    private const val HEAD_HEIGHT = 2.5


    private val areasCategory = SettingCategory("Commission Areas")
    private val emissariesCategory = SettingCategory("Emissaries")
    private val eventsCategory = SettingCategory("Events")
    private val raffleAlertCategory = SettingCategory("Raffle Alert")

    private val showAreas by BooleanSetting(
        name = "Commission Areas",
        description = "Show waypoints to the areas of your commissions",
        default = true
    ).category(areasCategory)

    private val hideInsideArea by BooleanSetting(
        name = "Hide when inside Area",
        description = "Hide the waypoint of the area you are in",
        default = true
    ).category(areasCategory).dependsOn { showAreas }

    private val areaColor by ColorSetting(
        name = "Area Waypoint Color",
        default = Color(69, 189, 224),
        allowAlpha = false
    ).category(areasCategory).dependsOn { showAreas }


    private val showEmissaries by BooleanSetting(
        name = "Emissaries",
        description = "Show waypoints to the Emissaries",
        default = true
    ).category(emissariesCategory)

    private val onlyWhenCompleted by BooleanSetting(
        name = "Only When Completed",
        description = "Only show Emissaries while you have a completed commission to claim",
        default = true
    ).category(emissariesCategory).dependsOn { showEmissaries }

    private val emissaryMode by SelectorSetting(
        name = "Shown Emissaries",
        description = "Which Emissaries to show",
        default = EmissaryMode.NEAREST
    ).category(emissariesCategory).dependsOn { showEmissaries }

    private val emissaryColor by ColorSetting(
        name = "Emissary Color",
        default = Color(255, 170, 0),
        allowAlpha = false
    ).category(emissariesCategory).dependsOn { showEmissaries }


    private val showFallenStar by BooleanSetting(
        name = "Fallen Star",
        description = "Show the area of the last Fallen Star in this lobby, where the Star Sentries are",
        default = true
    ).category(eventsCategory)

    private val showRaffle by BooleanSetting(
        name = "Raffle",
        description = "Show the area of the running Raffle",
        default = true
    ).category(eventsCategory)

    private val eventsNeedCommission by BooleanSetting(
        name = "Events Only For Commissions",
        description = "Only show the Fallen Star and the Raffle if you have a commission for them",
        default = true
    ).category(eventsCategory).dependsOn { showFallenStar || showRaffle }

    private val eventColor by ColorSetting(
        name = "Event Color",
        default = Color(255, 85, 255),
        allowAlpha = false
    ).category(eventsCategory).dependsOn { showFallenStar || showRaffle }


    private val raffleAlert by BooleanSetting(
        name = "Raffle Closing Alert",
        description = "Show a reminder on screen 10 seconds before the Raffle closes",
        default = true
    ).category(raffleAlertCategory)

    private val raffleAlertHud by HudSetting(
        name = "Move Raffle Alert",
        defaultText = RAFFLE_ALERT_TEXT,
        defaultScale = 2f
    ).category(raffleAlertCategory).dependsOn { raffleAlert }


    private val textScale by SliderSetting(
        name = "Text Scale",
        description = "Size of the waypoint text",
        default = 1.0,
        min = 0.5,
        max = 2.0,
        increment = 0.1
    )

    override fun onEnable() {
        super.onEnable()
        raffleAlertHud.visible = false
    }

    @EventHandler
    fun onChat(event: ChatMessageEvent) {
        if (!raffleAlert || !event.unformattedMessage.trim().startsWith(RAFFLE_CLOSING)) return
        raffleAlertHud.text = RAFFLE_ALERT_TEXT
        raffleAlertHud.showForXServerTicks(RAFFLE_ALERT_TICKS)
    }

    @EventHandler
    fun onHud(event: HudRenderEvent) {
        val playerPosition = mc.player?.position() ?: return
        if (!LocationUtils.isIn(Location.DwarvenMines)) return

        val inGlaciteArea = CommissionUtils.isInGlaciteArea(playerPosition.z)
        if (showAreas && !inGlaciteArea) {
            activeAreas().forEach { event.renderWaypoint(it.displayName, it.position, playerPosition, areaColor) }
        }
        if (!inGlaciteArea) event.renderEvents(playerPosition)
        if (showEmissaries && (!onlyWhenCompleted || CommissionUtils.commissions.any { it.isDone })) {
            shownEmissaries(playerPosition, inGlaciteArea).forEach {
                event.renderWaypoint("Emissary ${it.displayName}", it.position, playerPosition, emissaryColor)
            }
        }
    }

    private fun HudRenderEvent.renderEvents(playerPosition: Vec3) {
        val star = DwarvenEventTracker.fallenStar
        if (star != null && showFallenStar && isEventWanted(fallenStarCommissions)) {
            renderEvent("Fallen Star", star, "${formatDuration(star.ageSeconds)} ago", playerPosition)
        }
        val raffle = DwarvenEventTracker.raffle
        if (raffle != null && showRaffle && isEventWanted(raffleCommissions)) {
            val secondsLeft = DwarvenEventTracker.RAFFLE_SECONDS - raffle.ageSeconds
            renderEvent("Raffle", raffle, "${formatDuration(secondsLeft)} left", playerPosition)
        }
    }

    private fun HudRenderEvent.renderEvent(name: String, event: DwarvenEvent, time: String, playerPosition: Vec3) {
        val position = eventAreaPositions[event.area] ?: return
        renderWaypoint("$name: ${event.area}", position, playerPosition, eventColor, time)
    }

    private fun isEventWanted(keywords: List<String>): Boolean =
        !eventsNeedCommission || CommissionUtils.commissions.any { commission ->
            !commission.isDone && keywords.any { it in commission.name }
        }

    private fun activeAreas(): List<CommissionArea> {
        val openCommissions = CommissionUtils.commissions.filterNot { it.isDone }
        return CommissionArea.entries.filter { area ->
            openCommissions.any { area.commissionKeyword in it.name } && !(hideInsideArea && isInside(area))
        }
    }

    private fun isInside(area: CommissionArea): Boolean =
        CommissionUtils.currentArea?.contains(area.displayName) == true

    private fun shownEmissaries(playerPosition: Vec3, inGlaciteArea: Boolean): List<Emissary> {
        val reachable = Emissary.entries.filter { it.inGlaciteArea == inGlaciteArea }
        return when (emissaryMode) {
            EmissaryMode.ALL -> reachable
            EmissaryMode.NEAREST -> listOfNotNull(reachable.minByOrNull { it.position.distanceToSqr(playerPosition) })
        }
    }

    private fun HudRenderEvent.renderWaypoint(
        label: String,
        position: Vec3,
        playerPosition: Vec3,
        color: Color,
        time: String? = null
    ) {
        val scale = textScale.toFloat()
        val textPosition = position.add(0.0, HEAD_HEIGHT, 0.0)
        val details = listOfNotNull("${playerPosition.distanceTo(position).toInt()}m", time).joinToString(", ")
        // Events share the position of a commission area, so they go above its label.
        val yOffset = if (time == null) 0f else -2 * LINE_HEIGHT * scale
        renderWorldText(context, textPosition, label, scale, color.rgb, yOffset)
        renderWorldText(context, textPosition, "§7$details", scale, yOffset = yOffset + LINE_HEIGHT * scale)
    }
}
