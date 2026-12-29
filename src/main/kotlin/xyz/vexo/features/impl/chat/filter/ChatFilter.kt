package xyz.vexo.features.impl.chat.filter

import net.minecraft.network.chat.Component
import xyz.vexo.Vexo.mc
import xyz.vexo.config.impl.ButtonSetting
import xyz.vexo.config.impl.SelectorOption
import xyz.vexo.config.impl.SelectorSetting
import xyz.vexo.config.impl.StringSetting
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ChatMessageCancelEvent
import xyz.vexo.features.Module
import xyz.vexo.features.impl.chat.rules.BuiltInRules
import xyz.vexo.features.impl.chat.rules.CustomFilterRules
import xyz.vexo.features.impl.chat.rules.FilterRulesGui
import xyz.vexo.utils.Location
import xyz.vexo.utils.LocationUtils
import xyz.vexo.utils.modClickableMessage
import xyz.vexo.utils.modMessage
import xyz.vexo.utils.removeFormatting
import xyz.vexo.features.impl.chat.filter.FilterPatterns as Patterns

object ChatFilter : Module(
    name = "Chat Filter",
    description = "Hides or compacts spammy chat messages",
    toggled = false
) {
    private enum class HideMode(override val displayName: String) : SelectorOption {
        SHOW("Show"),
        HIDE("Hide")
    }

    private enum class RareDropMode(override val displayName: String) : SelectorOption {
        SHOW("Show"),
        HIDE("Hide"),
        HIDE_IN_DUNGEONS("Hide in Dungeons")
    }

    private enum class CompactMode(override val displayName: String) : SelectorOption {
        SHOW("Show"),
        HIDE("Hide"),
        COMPACT("Compact")
    }

    private val editRules by ButtonSetting("Edit Chat Filter Rules", "Switch off or change single messages") {
        mc.gui.setScreen(FilterRulesGui(mc.gui.screen(), builtInTab = true))
    }

    private fun hideable(name: String, default: HideMode, description: String = "") =
        SelectorSetting(name, description, default)

    private fun compactable(name: String, default: CompactMode, description: String = "") =
        SelectorSetting(name, description, default)

    private fun format(name: String, default: String, mode: () -> CompactMode) =
        StringSetting(name, "Compact format: & for colors, {placeholders} for values", default)
            .apply { dependsOn { mode() == CompactMode.COMPACT } }

    private val randomSpam by hideable("Random Spam", HideMode.HIDE)
    private val dungeonSpam by hideable("Dungeon Spam", HideMode.HIDE)
    private val sackSpam by hideable("Sack Spam", HideMode.HIDE)
    private val rareDrops by SelectorSetting("Rare Drop Messages", default = RareDropMode.HIDE_IN_DUNGEONS)
    private val shardDrops by hideable("Shard Drop Messages", HideMode.HIDE)
    private val ringOfLove by hideable("Ring of Love Messages", HideMode.HIDE)
    private val tedKernel by hideable("Ted Kernel Message", HideMode.HIDE)
    private val muteMessages by hideable("Mute Messages", HideMode.SHOW)
    private val safari by hideable("Safari Messages", HideMode.HIDE)
    private val kuudraElle by hideable("Kuudra Elle Messages", HideMode.HIDE)
    private val separatorLines by hideable("Separator Lines", HideMode.HIDE, "Removes the lines but keeps the text between them")
    private val ringReminders by hideable("Repeated Call Reminders", HideMode.SHOW)
    private val bazaar by hideable("Bazaar Messages", HideMode.SHOW)

    private val autopet by compactable("Autopet Messages", CompactMode.COMPACT)
    private val autopetFormat by format("Autopet Format", "&b&lPET! &f{pet} &7Lvl {level}{count}") { autopet }

    private val pickaxeCooldown by compactable("Pickaxe Cooldown Messages", CompactMode.COMPACT)
    private val pickaxeCooldownFormat by format("Pickaxe Cooldown Format", "&6&lPICKAXE! &7Cooldown: &c{time}s") { pickaxeCooldown }

    private val lootShare by compactable("Loot Share Messages", CompactMode.COMPACT)
    private val lootShareFormat by format("Loot Share Format", "&e&lLS! &7{amount}&a{shard} &7by &b{player}") { lootShare }

    private val capture by compactable("Capture Messages", CompactMode.COMPACT)
    private val captureFormat by format("Capture Format", "&a&lCAP! &7{amount}&9{creature}") { capture }

    private val torrhus by compactable("Torrhus Messages", CompactMode.COMPACT, "Compact also hides the honeyhive noise")
    private val torrhusFormat by format("Torrhus Format", "&6&lHIVE! &8{count1}&f{item1}&7, &8{count2}&6{item2}") { torrhus }

    private val hoppity by compactable("Hoppity Messages", CompactMode.COMPACT)
    private val hoppityFormat by format("Hoppity Format", "&d&lHOPPITY! &f{rabbit} &7({rarityColor}{rarity}&7)") { hoppity }
    private val hoppityDuplicateFormat by format(
        "Hoppity Duplicate Format",
        "&d&lHOPPITY! &f{rabbit} &7({rarityColor}{rarity}&7) Duplicate &8· &6{chocolate} &7Chocolate"
    ) { hoppity }

    private val stash by compactable("Stash Messages", CompactMode.SHOW, "Compact also hides the follow-up lines")
    private val stashFormat by format("Stash Format", "&6&lSTASH! &f{count}x {kind} &7— click to view") { stash }

    private val rarityColors = mapOf(
        "COMMON" to "§7",
        "UNCOMMON" to "§a",
        "RARE" to "§9",
        "EPIC" to "§5",
        "LEGENDARY" to "§6",
        "MYTHIC" to "§d",
        "DIVINE" to "§b"
    )

    private var pendingRabbit: Map<String, String>? = null

    @EventHandler
    fun onChat(event: ChatMessageCancelEvent) {
        val message = event.unformattedMessage
        if (CustomFilterRules.handles(message)) return
        val consumed = handleHoppity(message) ||
            compact(message) ||
            isHidden(message) ||
            removeSeparatorLines(event.component)
        if (consumed) event.cancel()
    }

    private fun removeSeparatorLines(message: Component): Boolean {
        if (separatorLines != HideMode.HIDE || !SeparatorLines.isIn(message.string.removeFormatting())) return false
        SeparatorLines.removeFrom(message)?.let { text ->
            mc.execute { mc.gui.hud.chat.addClientSystemMessage(text) }
        }
        return true
    }

    private fun isHidden(message: String): Boolean =
        hiddenPatterns().any { it.containsMatchIn(message) }

    private fun hiddenPatterns(): List<Regex> = buildList {
        listOf(
            randomSpam to Patterns.randomSpam,
            dungeonSpam to Patterns.dungeonSpam,
            sackSpam to Patterns.sacks,
            shardDrops to Patterns.shardDrops,
            ringOfLove to Patterns.ringOfLove,
            tedKernel to Patterns.tedKernel,
            safari to Patterns.safari,
            kuudraElle to Patterns.kuudraElle,
            separatorLines to Patterns.separatorNoise,
            ringReminders to Patterns.ringReminders,
            bazaar to Patterns.bazaar
        ).forEach { (mode, patterns) -> if (mode == HideMode.HIDE) addAll(patterns) }

        if (areRareDropsHidden()) addAll(Patterns.rareDrops)

        addAll(hiddenWhenCompactable(autopet, listOf(Patterns.autopetAny)))
        addAll(hiddenWhenCompactable(pickaxeCooldown, listOf(Patterns.pickaxeCooldown)))
        addAll(hiddenWhenCompactable(lootShare, listOf(Patterns.lootShare)))
        addAll(hiddenWhenCompactable(capture, Patterns.capture))
        addAll(hiddenWhenCompactable(torrhus, listOf(Patterns.hive), noise = Patterns.torrhusNoise))
        addAll(hiddenWhenCompactable(hoppity, listOf(Patterns.hoppityFind, Patterns.hoppityDuplicate)))
        addAll(hiddenWhenCompactable(stash, listOf(Patterns.stash), noise = Patterns.stashNoise))
    }.filterNot(BuiltInRules::isOff)

    private fun areRareDropsHidden(): Boolean = when (rareDrops) {
        RareDropMode.SHOW -> false
        RareDropMode.HIDE -> true
        RareDropMode.HIDE_IN_DUNGEONS -> LocationUtils.isIn(Location.Dungeon)
    }

    private fun hiddenWhenCompactable(mode: CompactMode, main: List<Regex>, noise: List<Regex> = emptyList()) = when (mode) {
        CompactMode.HIDE -> main + noise
        CompactMode.COMPACT -> noise
        CompactMode.SHOW -> emptyList()
    }

    private fun handleHoppity(message: String): Boolean {
        if (hoppity != CompactMode.COMPACT) {
            pendingRabbit = null
            return false
        }

        pendingRabbit?.let { rabbit ->
            pendingRabbit = null
            val duplicate = Patterns.hoppityDuplicate.find(message)
            if (duplicate != null) {
                send(hoppityDuplicateFormat, rabbit + ("chocolate" to abbreviateNumber(duplicate.groupValues[1])))
                return true
            }
            send(hoppityFormat, rabbit)
        }

        val find = Patterns.hoppityFind.find(message) ?: return false
        val (rabbit, rarity) = find.destructured
        pendingRabbit = mapOf(
            "rabbit" to rabbit,
            "rarity" to rarity,
            "rarityColor" to (rarityColors[rarity.uppercase()] ?: "§7")
        )
        return true
    }

    private fun compact(message: String): Boolean {
        if (autopet == CompactMode.COMPACT) Patterns.autopet.find(message)?.let { match ->
            val (level, pet, count) = match.destructured
            send(autopetFormat, mapOf("level" to level, "pet" to pet, "count" to if (count.isEmpty()) "" else " x$count"))
            return true
        }

        if (pickaxeCooldown == CompactMode.COMPACT) Patterns.pickaxeCooldown.find(message)?.let { match ->
            send(pickaxeCooldownFormat, mapOf("time" to match.groupValues[1]))
            return true
        }

        if (lootShare == CompactMode.COMPACT) Patterns.lootShare.find(message)?.let { match ->
            val (amount, shard, player) = match.destructured
            send(lootShareFormat, mapOf("amount" to amountPrefix(amount), "shard" to shard, "player" to player))
            return true
        }

        if (capture == CompactMode.COMPACT) Patterns.capture.firstNotNullOfOrNull { it.find(message) }?.let { match ->
            val (creature, amount) = match.destructured
            send(captureFormat, mapOf("amount" to amountPrefix(amount), "creature" to creature))
            return true
        }

        if (torrhus == CompactMode.COMPACT) Patterns.hive.find(message)?.let { match ->
            val (item1, count1, item2, count2) = match.destructured
            send(torrhusFormat, mapOf("item1" to item1, "count1" to countPrefix(count1), "item2" to item2, "count2" to countPrefix(count2)))
            return true
        }

        if (stash == CompactMode.COMPACT) Patterns.stash.find(message.trim())?.let { match ->
            val (count, kind) = match.destructured
            val stashType = if (kind.startsWith("material")) "material" else "item"
            val text = MessageTemplate.formatChatMessage(stashFormat, mapOf("count" to count, "kind" to kind))
            modClickableMessage(text, "/viewstash $stashType", prefix = "")
            return true
        }

        return false
    }

    private fun send(template: String, values: Map<String, String>) =
        modMessage(MessageTemplate.formatChatMessage(template, values), prefix = "")

    private fun amountPrefix(amount: String) = if (amount == "a") "" else "$amount "

    private fun countPrefix(count: String) = if (count.isEmpty()) "" else "${count}x "

    private fun abbreviateNumber(raw: String): String {
        val value = raw.replace(",", "").toLongOrNull() ?: return raw
        return when {
            value >= 1_000_000 -> "%.1fM".format(value / 1_000_000.0)
            value >= 1_000 -> "%.1fK".format(value / 1_000.0)
            else -> value.toString()
        }
    }
}
