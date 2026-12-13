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

enum class MineshaftType {
    TOPA_1, TOPA_2,
    SAPP_1, SAPP_2,
    AMET_1, AMET_2,
    AMBE_1, AMBE_2,
    JADE_1, JADE_2,
    RUBY_1, RUBY_2, RUBY_C,
    ONYX_1, ONYX_2, ONYX_C,
    AQUA_1, AQUA_2, AQUA_C,
    CITR_1, CITR_2, CITR_C,
    PERI_1, PERI_2, PERI_C,
    JASP_1, JASP_C,
    OPAL_1, OPAL_C,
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
