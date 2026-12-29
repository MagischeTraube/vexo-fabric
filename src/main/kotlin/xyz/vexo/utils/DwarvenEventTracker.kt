package xyz.vexo.utils

import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ChatMessageEvent
import xyz.vexo.events.impl.ClientTickEvent
import xyz.vexo.events.impl.ServerLeaveEvent
import xyz.vexo.events.impl.WorldJoinEvent

class DwarvenEvent(val area: String) {
    private val startedAt = System.currentTimeMillis()

    val ageSeconds: Long get() = (System.currentTimeMillis() - startedAt) / 1000
}

object DwarvenEventTracker {
    const val RAFFLE_SECONDS = 180L

    private const val LOBBY_CHECK_INTERVAL_TICKS = 20
    private const val RAFFLE_STARTED = "RAFFLE STARTED!"
    private const val RAFFLE_ENDED = "RAFFLE ENDED!"
    private const val RAFFLE_CANCELLED = "The Raffle event was cancelled"

    private val fallenStarRegex = Regex("""^✯ A Fallen Star has crashed at [^A-Za-z]*(.+?)!""")
    private val raffleAreaRegex = Regex("""^Go to [^A-Za-z]*(.+?) \(or talk to""")
    private val lobbyRegex = Regex("""^\s*Server: (\S+)""")

    private class LobbyEvents(var fallenStar: DwarvenEvent? = null, var raffle: DwarvenEvent? = null)

    private val eventsByLobby = mutableMapOf<String, LobbyEvents>()
    private var current = LobbyEvents()
    private var lobbyKnown = false
    private var waitingForRaffleArea = false
    private var tick = 0

    val fallenStar: DwarvenEvent? get() = current.fallenStar
    val raffle: DwarvenEvent? get() = current.raffle?.takeIf { it.ageSeconds < RAFFLE_SECONDS }

    @EventHandler
    fun onChat(event: ChatMessageEvent) {
        if (!LocationUtils.isIn(Location.DwarvenMines)) return
        val line = event.unformattedMessage.trim()

        fallenStarRegex.find(line)?.let { current.fallenStar = DwarvenEvent(it.groupValues[1]) }
        when {
            line == RAFFLE_STARTED -> waitingForRaffleArea = true
            line == RAFFLE_ENDED || line.startsWith(RAFFLE_CANCELLED) -> {
                waitingForRaffleArea = false
                current.raffle = null
            }
            waitingForRaffleArea -> raffleAreaRegex.find(line)?.let {
                waitingForRaffleArea = false
                current.raffle = DwarvenEvent(it.groupValues[1])
            }
        }
    }

    @EventHandler
    fun onTick(event: ClientTickEvent) {
        if (lobbyKnown || ++tick % LOBBY_CHECK_INTERVAL_TICKS != 0) return
        if (!LocationUtils.isIn(Location.DwarvenMines)) return
        val lobby = TablistUtils.getEntries().firstNotNullOfOrNull { lobbyRegex.find(it)?.groupValues?.get(1) } ?: return
        lobbyKnown = true
        restore(lobby)
    }

    @EventHandler
    fun onWorldJoin(event: WorldJoinEvent) = leaveLobby()

    @EventHandler
    fun onLeave(event: ServerLeaveEvent) = leaveLobby()

    private fun restore(lobby: String) {
        val seenSinceJoin = current
        current = eventsByLobby.getOrPut(lobby) { LobbyEvents() }
        seenSinceJoin.fallenStar?.let { current.fallenStar = it }
        seenSinceJoin.raffle?.let { current.raffle = it }
    }

    private fun leaveLobby() {
        current = LobbyEvents()
        lobbyKnown = false
        waitingForRaffleArea = false
    }
}
