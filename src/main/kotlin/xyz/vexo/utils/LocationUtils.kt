package xyz.vexo.utils

import kotlin.jvm.optionals.getOrNull
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket
import xyz.vexo.Vexo.mc
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.MineshaftDetectedEvent
import xyz.vexo.events.impl.PacketReceiveEvent
import xyz.vexo.events.impl.ServerLeaveEvent
import xyz.vexo.events.impl.WorldJoinEvent

enum class Location(val displayName: String) {
    BackwaterBayou("Backwater Bayou"),
    CrimsonIsle("Crimson Isle"),
    CrystalHollows("Crystal Hollows"),
    DarkAuction("Dark Auction"),
    DeepCaverns("Deep Caverns"),
    Dungeon("Catacombs"),
    DungeonHub("Dungeon Hub"),
    DwarvenMines("Dwarven Mines"),
    End("The End"),
    Garden("Garden"),
    GoldMine("Gold Mine"),
    Hub("Hub"),
    JerrysWorkshop("Jerry's Workshop"),
    Kuudra("Kuudra"),
    LotusAtoll("Lotus Atoll"),
    Mineshaft("Mineshaft"),
    MoongladeMarsh("Moonglade Marsh"),
    PrivateIsland("Private Island"),
    Rift("The Rift"),
    Safari("Safari"),
    SpidersDen("Spider's Den"),
    ThePark("The Park"),
    TorrhusCanyon("Torrhus Canyon"),
    Unknown("Unknown");

    companion object {
        private val byLength = entries
            .filter { it != Unknown }
            .sortedByDescending { it.displayName.length }

        fun fromTabLine(line: String): Location =
            byLength.firstOrNull { line.contains(it.displayName, ignoreCase = true) } ?: Unknown
    }
}

enum class DungeonFloor {
    E,
    F1, F2, F3, F4, F5, F6, F7,
    M1, M2, M3, M4, M5, M6, M7;

    /** Floor number (0 for the Entrance). */
    val number: Int get() = name.drop(1).toIntOrNull() ?: 0

    val isMaster: Boolean get() = name.startsWith("M")

    companion object {
        fun fromId(id: String): DungeonFloor? = entries.firstOrNull { it.name == id }
    }
}

sealed interface RunLocation {
    data class Dungeon(val floor: DungeonFloor) : RunLocation
    data class Kuudra(val tier: Int) : RunLocation
}

/** The crystal layouts all have about the same route. */
private const val CRYSTAL_ROUTE = 1250.0

/**
 * Glacite Mineshaft variants as the scoreboard names them.
 *
 * @param gem The gem of a gem shaft, null for the others (Titanium, Umber, Tungsten, Vanguard, ...).
 * @param routeBlocks Gem blocks on the mining route of a gem shaft, rounded to 25, 0 for the others.
 * @param efficiencyFactor Multiplies the Mineshaft Efficiency setting: above 1 if the route has shorter ways between its
 * blocks than the average one, below 1 if they are longer.
 */
enum class MineshaftType(
    val gem: ShaftGem? = null,
    val routeBlocks: Double = 0.0,
    val efficiencyFactor: Double = 1.0
) {
    TOPA_1(ShaftGem.TOPAZ, 1800.0, 1.06),
    SAPP_1(ShaftGem.SAPPHIRE, 1200.0, 1.01),
    AMET_1(ShaftGem.AMETHYST, 1125.0, 0.93),
    AMBE_1(ShaftGem.AMBER, 1150.0, 0.99),
    JADE_1(ShaftGem.JADE, 1900.0, 1.04),
    RUBY_1(ShaftGem.RUBY, 1925.0, 0.99), RUBY_2(ShaftGem.RUBY, 1350.0, 0.95), RUBY_C(ShaftGem.RUBY, CRYSTAL_ROUTE, 0.94),
    ONYX_1(ShaftGem.ONYX, 1400.0, 0.99), ONYX_2(ShaftGem.ONYX, 1550.0, 1.02), ONYX_C(ShaftGem.ONYX, CRYSTAL_ROUTE, 1.00),
    AQUA_1(ShaftGem.AQUAMARINE, 1400.0, 1.01), AQUA_2(ShaftGem.AQUAMARINE, 1500.0, 0.99), AQUA_C(ShaftGem.AQUAMARINE, CRYSTAL_ROUTE, 1.00),
    CITR_1(ShaftGem.CITRINE, 1350.0, 1.00), CITR_2(ShaftGem.CITRINE, 1050.0, 1.00), CITR_C(ShaftGem.CITRINE, CRYSTAL_ROUTE, 1.00),
    PERI_1(ShaftGem.PERIDOT, 1575.0, 1.01), PERI_2(ShaftGem.PERIDOT, 1400.0, 1.02), PERI_C(ShaftGem.PERIDOT, CRYSTAL_ROUTE, 1.00),
    JASP_1(ShaftGem.JASPER, 1650.0, 1.02), JASP_C(ShaftGem.JASPER, CRYSTAL_ROUTE, 1.00),
    OPAL_1(ShaftGem.OPAL, 1675.0, 0.99), OPAL_C(ShaftGem.OPAL, CRYSTAL_ROUTE, 0.96),
    TITA_1,
    UMBE_1,
    TUNG_1,
    FAIR_1, // Vanguard
    LITT_L;

    val isCrystal: Boolean get() = name.endsWith("_C")

    companion object {
        private val tokenRegex = Regex(
            "(?<![A-Za-z0-9])(" + entries.joinToString("|") { it.name } + ")(?![A-Za-z0-9])"
        )

        fun fromText(text: String): MineshaftType? =
            tokenRegex.find(text)?.value?.let { code -> entries.firstOrNull { it.name == code } }
    }
}

object LocationUtils {

    private val AREA_PREFIXES = listOf("Area: ", "Dungeon: ")

    private val catacombsFloorRegex = Regex("""The Catacombs \((E|[FM][1-7])\)""")
    private val kuudraTierRegex = Regex("""Kuudra's Hollow \(T([1-5])\)""")

    var location: Location = Location.Unknown
        private set

    val isLocationKnown: Boolean get() = location != Location.Unknown

    @Volatile private var lastSeenRun: RunLocation? = null

    @Volatile private var lastSeenMineshaft: MineshaftType? = null

    val mineshaftType: MineshaftType?
        get() = if (isIn(Location.Mineshaft)) lastSeenMineshaft else null

    val dungeonFloor: DungeonFloor?
        get() = if (isIn(Location.Dungeon)) (lastSeenRun as? RunLocation.Dungeon)?.floor else null

    val isMasterMode: Boolean get() = dungeonFloor?.isMaster == true

    fun isIn(vararg locations: Location): Boolean = location in locations

    fun parseFloor(text: String): DungeonFloor? =
        if ("Queue" in text) null else catacombsFloorRegex.find(text)?.groupValues?.get(1)?.let(DungeonFloor::fromId)

    fun parseKuudraTier(text: String): Int? =
        kuudraTierRegex.find(text)?.groupValues?.get(1)?.toInt()

    private fun detectRun(text: String): RunLocation? {
        if ("Queue" in text) return null
        parseFloor(text)?.let { return RunLocation.Dungeon(it) }
        parseKuudraTier(text)?.let { return RunLocation.Kuudra(it) }
        return null
    }

    fun currentRunLocation(): RunLocation? = lastSeenRun
        ?: runCatching { ScoreboardUtils.getEntries().firstNotNullOfOrNull { detectRun(it) } }.getOrNull()

    fun currentFloor(): DungeonFloor? = (currentRunLocation() as? RunLocation.Dungeon)?.floor

    @EventHandler
    fun onWorldJoin(event: WorldJoinEvent) {
        location = Location.Unknown
        lastSeenMineshaft = null
    }

    @EventHandler
    fun onLeave(event: ServerLeaveEvent) {
        location = Location.Unknown
    }

    @EventHandler
    fun onPacket(event: PacketReceiveEvent) {
        when (val packet = event.packet) {
            is ClientboundPlayerInfoUpdatePacket -> handleTablist(packet)
            is ClientboundSetPlayerTeamPacket -> handleTeam(packet)
        }
    }

    private fun handleTablist(packet: ClientboundPlayerInfoUpdatePacket) {
        if (isLocationKnown) return
        if (ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME !in packet.actions()) return

        val line = packet.entries()
            .mapNotNull { it.displayName?.string }
            .firstOrNull { text -> AREA_PREFIXES.any { text.startsWith(it) } }
            ?: return

        val found = Location.fromTabLine(line)
        if (found != Location.Unknown) {
            location = found
        }
    }

    private fun handleTeam(packet: ClientboundSetPlayerTeamPacket) {
        val params = packet.parameters.getOrNull() ?: return
        val text = (params.playerPrefix.string + params.playerSuffix.string).removeFormatting()
        detectRun(text)?.let { lastSeenRun = it }
        MineshaftType.fromText(text)?.let {
            if (it == lastSeenMineshaft) return
            lastSeenMineshaft = it
            announceMineshaft()
        }
    }

    private fun announceMineshaft() {
        if (mineshaftType == null) return
        mc.execute { mineshaftType?.let { MineshaftDetectedEvent(it).postAndCatch() } }
    }
}
