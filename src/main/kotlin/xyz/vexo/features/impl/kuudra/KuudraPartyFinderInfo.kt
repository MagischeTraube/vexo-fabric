package xyz.vexo.features.impl.kuudra

import xyz.vexo.utils.formatNumber
import java.util.concurrent.ConcurrentHashMap
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.network.chat.Style
import xyz.vexo.Vexo
import xyz.vexo.config.impl.BooleanSetting
import xyz.vexo.config.impl.SelectorOption
import xyz.vexo.config.impl.SelectorSetting
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ChatMessageEvent
import xyz.vexo.events.impl.ClientTickEvent
import xyz.vexo.events.impl.TooltipEvent
import xyz.vexo.events.impl.WorldJoinEvent
import xyz.vexo.features.Module
import xyz.vexo.utils.KuudraPartyStats
import xyz.vexo.utils.modMessage
import xyz.vexo.utils.removeFormatting
import xyz.vexo.utils.showKuudraStats
import java.util.Optional

object KuudraPartyFinderInfo : Module(
    name = "Kuudra Party Finder Info",
    description = "Shows Kuudra stats behind each member in the party finder",
    toggled = false
){
    private val statsOnJoin by BooleanSetting(
        "Stats On Join",
        "Prints full Kuudra stats in chat when a player joins your party",
        default = true
    )

    private enum class KuudraTier(
        override val displayName: String
    ): SelectorOption {
        BASIC("Basic"),
        HOT("Hot"),
        BURNING("Burning"),
        FIERY("Fiery"),
        INFERNAL("Infernal")
    }

    private val selectedTier by SelectorSetting(
        "Kuudra Tier",
        "Which Kuudra tier should be displayed",
        default = KuudraTier.INFERNAL
    )

    private val debugPrefetch by BooleanSetting(
        "Debug Prefetch",
        "Prints how many players were queued when the party finder opens (diagnostic)",
        default = false
    )

    private val partyFinderJoinRegex = Regex("^Party Finder > (\\w{1,16}) joined the group! \\(Combat Level \\d+\\)$")

    private const val MAX_CACHE_SIZE = 300

    private const val PREFETCH_INTERVAL_TICKS = 10

    private val originalLines = ConcurrentHashMap<String, Component>()

    private var tickCounter = 0

    private var lastScreen: Screen? = null

    @EventHandler
    fun onWorldJoin(event: WorldJoinEvent) {
        originalLines.clear()
        KuudraPartyStats.clear()
        lastScreen = null
    }


    @EventHandler
    fun onTick(event: ClientTickEvent) {
        val screen = Vexo.mc.gui.screen()
        if (screen !is AbstractContainerScreen<*> || screen.title.string.removeFormatting() != "Party Finder") {
            lastScreen = null
            return
        }

        val justOpened = screen !== lastScreen
        if (!justOpened && ++tickCounter % PREFETCH_INTERVAL_TICKS != 0) return
        lastScreen = screen

        val queued = HashSet<String>()
        for (slot in screen.menu.slots) {
            if (!slot.hasItem()) continue
            val lore = slot.item.get(DataComponents.LORE)?.styledLines()
                ?.map { it.string.removeFormatting().trim() }
                ?: continue
            for (name in kuudraPartyMembers(lore)) if (queued.add(name)) KuudraPartyStats.get(name)
        }

        if (debugPrefetch && justOpened) {
            modMessage("§7[Prefetch] party finder open — queued §f${queued.size}§7 players")
        }
    }


    private fun kuudraPartyMembers(lore: List<String>): List<String> {
        if (lore.none { it.startsWith("Tier:") }) return emptyList()
        val membersIndex = lore.indexOfFirst { it == "Members:" }
        if (membersIndex == -1) return emptyList()

        val names = ArrayList<String>()
        for (i in (membersIndex + 1) until lore.size) {
            val text = lore[i]
            if (text.isEmpty() || text.startsWith("Click to join") || text.startsWith("Empty")) break
            val name = text.substringBefore('(').substringBefore(':').trim()
            if (name.isNotEmpty() && name.all { it.isLetterOrDigit() || it == '_' }) names.add(name)
        }
        return names
    }

    @EventHandler
    fun triggerOnPartyFinderJoin(event: ChatMessageEvent) {
        if (!statsOnJoin) return
        val match = partyFinderJoinRegex.find(event.unformattedMessage.trim()) ?: return
        showKuudraStats(match.groupValues[1])
    }

    @EventHandler
    fun onTooltip(event: TooltipEvent) {
        val screen = event.screen
        if (screen !is AbstractContainerScreen<*>) return
        if (screen.title.string.removeFormatting() != "Party Finder") return

        val lines = event.lines
        if (lines.isEmpty()) return
        if (!lines[0].string.removeFormatting().endsWith("Party")) return

        if (lines.none { it.string.removeFormatting().trim().startsWith("Tier:") }) return

        val membersIndex = lines.indexOfFirst { it.string.removeFormatting().trim() == "Members:" }
        if (membersIndex == -1) return

        for (i in (membersIndex + 1) until lines.size) {
            val text = lines[i].string.removeFormatting().trim()
            if (text.isEmpty() || text.startsWith("Click to join") || text.startsWith("Empty")) break

            val name = text.substringBefore('(').substringBefore(':').trim()
            if (name.isEmpty() || !name.all { it.isLetterOrDigit() || it == '_' }) continue

            val original = originalLines.getOrPut(name) {
                if (originalLines.size >= MAX_CACHE_SIZE) originalLines.clear()
                lines[i]
            }
            lines[i] = buildLine(original, name)
        }
    }

    private fun buildLine(original: Component, name: String): Component {
        val suffix = when (val stats = KuudraPartyStats.get(name)) {
            null -> " §8[...]"
            else -> if (stats.isError) {
                " §c[?]"
            } else {
                val runs = stats.runs[selectedTier.name.lowercase()] ?: 0

                " §8| §dRuns §f${formatNumber(runs, 0, grouping = true)}" +
                        " §8· §aC: §f${stats.cataLevel}" +
                        " §8· §bMP §f${formatNumber(stats.magicalPower, 0, grouping = true)}" +
                        " §8· §7Rend ${if (stats.rendBone) "§a✔" else "§c✘"}"
            }
        }

        val unformattedOriginal = original.string.removeFormatting()
        val nameIndex = unformattedOriginal.indexOf(name)
        val cutLength = if (nameIndex != -1) nameIndex + name.length else name.length

        val nameComp = buildPrefixComponent(original, cutLength)
        return Component.empty().append(nameComp).append(Component.literal(suffix))
    }

    private fun buildPrefixComponent(original: Component, length: Int): MutableComponent {
        val base: MutableComponent = Component.empty()
        var consumed = 0

        original.visit<Unit>({ style, rawText ->
            val segmentText = rawText.removeFormatting()

            if (consumed < length) {
                val remaining = length - consumed
                val part = if (segmentText.length <= remaining) segmentText else segmentText.substring(0, remaining)
                if (part.isNotEmpty()) {
                    base.append(Component.literal(part).withStyle(style))
                }
            }

            consumed += segmentText.length
            Optional.empty()
        }, Style.EMPTY)

        return base
    }
}
