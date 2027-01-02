package xyz.vexo.features.impl.mining

import xyz.vexo.utils.formatNumber
import java.util.Optional
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import net.minecraft.network.chat.TextColor
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import xyz.vexo.utils.PanelSide
import xyz.vexo.Vexo.mc
import xyz.vexo.events.EventBus
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ClientTickEvent
import xyz.vexo.events.impl.GuiRenderEvent
import xyz.vexo.events.impl.HudRenderEvent
import xyz.vexo.events.impl.ServerLeaveEvent
import xyz.vexo.mixin.AbstractContainerScreenAccessor
import xyz.vexo.utils.ConsumableTracker
import xyz.vexo.utils.ConsumableTracker.Consumable
import xyz.vexo.utils.GearItem
import xyz.vexo.utils.HotmPerk
import xyz.vexo.utils.LanternTracker
import xyz.vexo.utils.Location
import xyz.vexo.utils.LocationUtils
import xyz.vexo.utils.MayorState
import xyz.vexo.utils.MayorTracker
import xyz.vexo.utils.MiningLoadout
import xyz.vexo.utils.MiningStat
import xyz.vexo.utils.MiningStats
import xyz.vexo.utils.MiningUtils
import xyz.vexo.utils.ShaftGem
import xyz.vexo.utils.chatbuttons.CallbackButton
import xyz.vexo.utils.logInfo
import xyz.vexo.utils.modButtonsMessage
import xyz.vexo.utils.modMessage
import xyz.vexo.utils.removeFormatting
import xyz.vexo.utils.renderSidePanel
import xyz.vexo.utils.renderSlotHighlights
import xyz.vexo.utils.renderString
import xyz.vexo.utils.renderedWidth

/**
 * Guided scan started with `/vexo miningstats`. It only tells the user which menu to open and which
 * slot to click, and reads menus the user opened. It never clicks, sends commands or opens menus.
 * Everything it reads goes to the log, the chat only gets instructions.
 *
 * Only subscribed to the [EventBus] while a scan is running.
 */
object MiningStatsScanner {
    /**
     * The steps in scan order. Each loadout is read completely (HOTM tree, then stats with gear and pet) before
     * the next one, what doesn't depend on the loadout is read once.
     *
     * @param title Shown above the instructions.
     */
    private enum class Step(val title: String) {
        SPAWNING_LOADOUT("Spawning: loadout"),
        SPAWNING_HOTM("Spawning: HOTM perks"),
        SPAWNING_STATS("Spawning: stats and pet"),
        MINING_LOADOUT("Mineshaft: loadout"),
        MINING_HOTM("Mineshaft: HOTM perks"),
        MINING_STATS("Mineshaft: stats and pet"),
        SHARDS("Mining shards"),
        MILESTONES("Corpse milestones");

        val isLoadout: Boolean get() = this == SPAWNING_LOADOUT || this == MINING_LOADOUT
    }

    /** A pet as the menus show it, e.g. "[Lvl 100] Glacite Golem". */
    private class Pet(val name: String, val level: Int)

    /**
     * An item of the open menu with its text already stripped of formatting.
     *
     * @param slot The slot holding the item.
     */
    private class MenuItem(val slot: Slot) {
        val stack: ItemStack = slot.item
        val name: String = stack.hoverName.string.removeFormatting().trim()
        val lore: List<String> = stack.loreLines().map { it.string.removeFormatting().trim() }
    }

    private const val SCAN_INTERVAL_TICKS = 5
    private const val HIGHLIGHT_COLOR = 0x9055FF55.toInt()

    private const val SKYBLOCK_MENU_TITLE = "SkyBlock Menu"
    private const val HOTM_TITLE = "Heart of the Mountain"
    private const val PENDANT_OF_DIVAN = "Pendant of Divan"

    private val statsMenuRegex = Regex("Stats & Equipment|Your Equipment and Stats")
    private val statsButtonRegex = Regex("Stats & Equipment|Your SkyBlock Profile")

    /** Rarity line of real items, which have stat lines of their own. */
    private val gearRegex = Regex("""\b(?:COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL)\b""")

    /** Rarity line of a drill, the trailing character is the obfuscated one of recombobulated items. */
    private val drillRegex = Regex("""\b(?:COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL) DRILL(?:\s+\S)?$""")
    private val equipmentRegex =
        Regex("""\b(?:COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL) (NECKLACE|CLOAK|BELT|GLOVES)\b""")
    private val armorSlots = mapOf(
        EquipmentSlot.HEAD to "HELMET",
        EquipmentSlot.CHEST to "CHESTPLATE",
        EquipmentSlot.LEGS to "LEGGINGS",
        EquipmentSlot.FEET to "BOOTS"
    )
    private val petRegex = Regex("""\[Lvl (\d+)] (?:\[\d+✦] )?([A-Za-z][A-Za-z' -]*[A-Za-z])""")
    private val perkLevelRegex = Regex("""^Level (\d+)(?:/(\d+))?\b.*""")
    private val perkLockedRegex = Regex("""^Requires.*|.*Mountain!$|^Click to unlock!$""")
    private val perkEnabledRegex = Regex("ENABLED|SELECTED")

    private val attributeMenuRegex = Regex("""(?:\(\d+/\d+\) )?Attribute Menu.*""")
    private val filterButtonRegex = Regex(""".*\b(?:Filter|Sort)\b.*""")
    private val corpseMilestonesRegex = Regex(""".*Corpse Milestones?.*""")

    /** Attribute level at the end of an item name, e.g. "Abyssal Miner X". */
    private val trailingLevelRegex = Regex("""\s([IVX]+|\d+)$""")
    /** Attribute level in a lore line, e.g. "Level: 7", "Level 7/10" or "7/10". */
    private val loreLevelRegex = Regex("""^(?:Level:?\s*([IVX]+|\d+)|.*?\b(\d+)/10\b).*""")
    private val lockedRegex = Regex(""".*\b(?:Locked|LOCKED|Not unlocked|NOT UNLOCKED|not syphoned)\b.*""", RegexOption.IGNORE_CASE)

    private val milestoneNameRegex = Regex("""^(?:Frozen )?(?:Corpse )?Milestone ([IVX]+|\d+)\b.*""")
    private val milestoneReachedRegex = Regex(""".*\b(?:UNLOCKED|REACHED|CLAIMED|COMPLETED?)\b.*""", RegexOption.IGNORE_CASE)
    private val corpsesLootedRegex = Regex("""^(?:Total )?(?:Frozen )?Corpses? (?:Looted|Opened):?\s*([\d,]+).*""", RegexOption.IGNORE_CASE)

    /** Corpses needed for the milestones I to VII. */
    private val MILESTONE_CORPSES = listOf(10, 25, 50, 100, 250, 500, 1000)

    /** Used to tell perks apart from other items and to notice an incomplete scan. */
    private val knownPerks = setOf(
        "Mining Speed", "Mining Fortune", "Titanium Insanium", "Luck of the Cave", "Efficient Miner",
        "Quick Forge", "Old-School", "Professional", "Mole", "Gem Lover", "Seasoned Mineman",
        "Fortunate Mineman", "Blockhead", "Keep It Cool", "Lonesome Miner", "Great Explorer", "Powder Buff",
        "Speedy Mineman", "Subterranean Fisher", "Sky Mall", "Precision Mining", "Front Loaded", "Daily Grind",
        "Daily Powder", "Pickobulus", "Mining Speed Boost", "Maniac Miner", "Sheer Force", "Tunnel Vision",
        "Core of the Mountain", "No Stone Unturned", "Strong Arm", "Steady Hand", "Warm Heart", "Surveyor",
        "Metal Head", "Rags to Riches", "Eager Adventurer", "Crystalline", "Gifts from the Departed",
        "Mining Master", "Dead Man's Chest", "Vanguard Seeker", "Mineshaft Mayhem", "Gemstone Infusion",
        "Miner's Blessing"
    )

    private var running = false
    private var tick = 0
    private var step = Step.SPAWNING_LOADOUT

    private var instruction = ""
    private var highlights: Map<Slot, Int> = emptyMap()
    private var lastMenuState: List<String> = emptyList()

    /** What was read of the loadout being scanned, moved to [spawning] or [mining] once its steps are done. */
    private var loadout = MiningLoadout()
    private var spawning = MiningLoadout()
    private var mining = MiningLoadout()
    private var scannedMayor = MayorState.NONE
    private var scannedWithFlask = false
    private var sawHotmTop = false
    private var sawHotmBottom = false
    private var shards: MutableMap<String, Int>? = null
    private var corpseMilestone: Int? = null

    /**
     * Starts a new scan, initializes its state and subscribes to the events needed to guide the user.
     * The selected mayor and active Fiesta Flask are captured here so the scan uses consistent bonus values.
     */
    fun start() {
        if (mc.player == null) return
        clear()
        running = true
        EventBus.subscribe(this)

        modMessage("§aMining scan started. §7Follow the instructions, you do every click yourself.")
        modMessage("§7Use §f/vexo miningstats skip §7to skip a step or §f/vexo miningstats cancel §7to stop.")
        if (!LocationUtils.isIn(Location.DwarvenMines)) {
            modMessage("§eGo to the Dwarven Mines for the best results.")
        }
        scannedMayor = MineshaftGuide.selectedMayor()
        scannedWithFlask = scannedMayor.hasFiesta && MineshaftGuide.isFlaskActive(fiesta = true)
        modMessage("§7Mayor: §f${scannedMayor.displayName} §7(set in the Mineshaft Guide, default: detected)")
        goTo(Step.SPAWNING_LOADOUT)
        update()
    }

    fun cancel() {
        if (!running) return modMessage("§cNo mining scan is running.")
        stop()
        modMessage("§cMining scan cancelled, nothing was saved.")
    }

    /** The user confirms that the loadout of the current step is equipped, the mod can't know which one is. */
    fun ready() {
        if (!running) return modMessage("§cNo mining scan is running.")
        if (!step.isLoadout) return modMessage("§eThere is no loadout to confirm right now.")
        advance()
    }

    /** Skips the current step. Skipping a loadout skips its scan too, the other loadout is used for both then. */
    fun skip() {
        if (!running) return modMessage("§cNo mining scan is running.")
        modMessage("§eSkipped: §f${step.title}")
        when (step) {
            Step.SPAWNING_LOADOUT -> goTo(Step.MINING_LOADOUT)
            Step.MINING_LOADOUT -> goTo(Step.SHARDS)
            else -> advance()
        }
    }

    @EventHandler
    fun onTick(event: ClientTickEvent) {
        if (++tick % SCAN_INTERVAL_TICKS == 0) update()
    }

    @EventHandler
    fun onLeave(event: ServerLeaveEvent) = stop()

    @EventHandler
    fun onHud(event: HudRenderEvent) {
        if (mc.gui.screen() is AbstractContainerScreen<*>) return
        val title = "§b§lMining Scan §7(${step.ordinal + 1}/${Step.entries.size}) §f${step.title}"
        val centerX = mc.window.guiScaledWidth / 2f
        val y = mc.window.guiScaledHeight / 4f

        (listOf(title) + instruction.lines().map { "§e$it" }).forEachIndexed { i, line ->
            renderString(event.context, line, centerX - renderedWidth(line) / 2f, y + i * 12, 1f)
        }
    }

    /** Draws the highlights that are still in the menu (it may have changed since the last update) and the side panel. */
    @EventHandler
    fun onGuiRender(event: GuiRenderEvent) {
        val screen = event.screen as? AbstractContainerScreen<*> ?: return
        val current = highlights.filterKeys { it in screen.menu.slots }
        renderSlotHighlights(event.context, screen, current)

        val accessor = screen as AbstractContainerScreenAccessor
        val lines = listOf(
            "§b§lMining Scan §7(${step.ordinal + 1}/${Step.entries.size})",
            "§f${step.title}"
        ).plus(instruction.lines().map { "§e$it" }).map { Component.literal(it) }
        renderSidePanel(
            event.context, accessor.vexoLeftPos(), accessor.vexoTopPos(), accessor.vexoImageWidth(),
            screen.width, lines, side = PanelSide.AUTO
        )
    }

    /** Resets all scan progress and collected data so a new scan starts without leftover values. */
    private fun clear() {
        tick = 0
        step = Step.SPAWNING_LOADOUT
        lastMenuState = emptyList()
        guide("")
        loadout = MiningLoadout()
        spawning = MiningLoadout()
        mining = MiningLoadout()
        scannedMayor = MayorState.NONE
        scannedWithFlask = false
        sawHotmTop = false
        sawHotmBottom = false
        shards = null
        corpseMilestone = null
    }

    private fun stop() {
        running = false
        highlights = emptyMap()
        EventBus.unsubscribe(this)
    }

    /**
     * Sets the instruction shown on screen and next to menus.
     *
     * @param text The instruction, one line per step of it.
     * @param slots Slots to highlight, null ones are ignored.
     */
    private fun guide(text: String, vararg slots: Slot?) {
        instruction = text
        highlights = slots.filterNotNull().associateWith { HIGHLIGHT_COLOR }
    }

    /**
     * Completes the current step and moves to the next one.
     * Loadout data is only committed after its stats step, ensuring the collected data belongs to the confirmed loadout.
     */
    private fun advance() {
        when (step) {
            Step.SPAWNING_STATS -> spawning = loadout
            Step.MINING_STATS -> mining = loadout
            else -> {}
        }
        goTo(Step.entries.getOrNull(step.ordinal + 1) ?: return finish())
    }

    /** Changes the current scan step, clears previous instructions and initializes loadout steps when necessary. */
    private fun goTo(next: Step) {
        step = next
        guide("")
        if (next.isLoadout) startLoadout()
    }

    /** Forgets what was read of the last loadout and asks for the one of the current step. */
    private fun startLoadout() {
        loadout = MiningLoadout()
        sawHotmTop = false
        sawHotmBottom = false
        val asked = step
        modButtonsMessage(
            "§eEquip Loadout §f${loadoutName()} §7(HOTM tree, armor, drill and pet)§e, then confirm:",
            listOf(CallbackButton("Loadout equipped", "Continue the scan", ChatFormatting.GREEN) {
                if (running && step == asked) advance()
            })
        )
    }

    /** Name of the loadout the current step asks for, as set in the [LoadoutSwapReminder]. */
    private fun loadoutName(): String =
        if (step == Step.SPAWNING_LOADOUT) LoadoutSwapReminder.spawningLoadout else LoadoutSwapReminder.miningLoadout

    /**
     * Logs what the scan read, the chat only gets instructions.
     *
     * @param message The text to log, formatting codes are removed.
     */
    private fun log(message: String) = logInfo("[Mining Scan] " + message.removeFormatting())

    /**
     * Checks the currently open menu and delegates reading to the handler for the active scan step.
     * Menu contents must remain unchanged between updates before they are considered settled and safe to read.
     */
    private fun update() {
        val screen = mc.gui.screen() as? AbstractContainerScreen<*>
        val title = screen?.title?.string?.removeFormatting()?.trim().orEmpty()
        val items = screen?.menu?.slots.orEmpty()
            .filter { it.container !is Inventory && it.hasItem() }
            .map(::MenuItem)

        val state = items.map { "${it.slot.index}:${it.name}:${it.lore.hashCode()}" } + title
        val settled = items.isNotEmpty() && state == lastMenuState
        lastMenuState = state

        when (step) {
            Step.SPAWNING_LOADOUT, Step.MINING_LOADOUT -> guide(
                "Equip Loadout ${loadoutName()}\nThen click the button in the chat or type /vexo miningstats ready"
            )
            Step.SPAWNING_HOTM, Step.MINING_HOTM -> updateHotm(title, items, settled)
            Step.SPAWNING_STATS, Step.MINING_STATS -> updateStats(title, items, settled)
            Step.SHARDS -> updateShards(title, items, settled)
            Step.MILESTONES -> updateMilestones(title, items, settled)
        }
    }

    /**
     * Reads the stats, pet and gear from the stats menu. Menus are filled after they open, so every reader only trusts
     * the content once it stopped changing between two ticks.
     *
     * @param title Title of the open menu, empty if none is open.
     * @param items Items of the open menu without the player inventory.
     * @param settled Whether the menu content is the same as on the last update.
     */
    private fun updateStats(title: String, items: List<MenuItem>, settled: Boolean) {
        val held = mc.player?.mainHandItem?.takeIf(::isDrill)
            ?: return guide("Hold your drill in your hand")

        when {
            statsMenuRegex.matches(title) -> {
                if (!settled) return guide("Reading menu...")

                val stats = items.filter { item -> item.lore.none(gearRegex::containsMatchIn) && !petRegex.containsMatchIn(item.name) }
                    .flatMap { it.lore }
                    .mapNotNull(MiningStat::parseLine)
                    .toMap()
                if (stats.isEmpty()) return guide("No mining stats found in this menu")

                val pet = readMenuPet(items)
                val drillLore = held.loreLines().map { it.string.removeFormatting().trim() }
                loadout = loadout.copy(
                    stats = withoutConsumables(withoutLantern(stats)),
                    location = LocationUtils.location,
                    pet = pet?.name,
                    petLevel = pet?.level ?: 0,
                    drill = held.hoverName.string.removeFormatting().trim(),
                    drillEnchants = readDrillEnchants(drillLore),
                    fuelTank = drillLore.firstNotNullOfOrNull { fuelTankRegex.find(it)?.groupValues?.get(1) },
                    pendantOfDivan = items.any { PENDANT_OF_DIVAN in it.name },
                    gemFortuneEquipment = readGemFortuneEquipment(items),
                    gear = readGear(held, items)
                )
                log("Read ${stats.size} mining stats")
                advance()
            }

            title == SKYBLOCK_MENU_TITLE -> guideTo(items, statsButtonRegex, "Click \"Stats & Equipment\"")

            else -> guide("Open your stats menu: type /stats")
        }
    }

    /** The held drill, the worn armor and the equipment in the stats menu. */
    private fun readGear(drill: ItemStack, items: List<MenuItem>): List<GearItem> {
        val armor = armorSlots.mapNotNull { (slot, slotName) ->
            mc.player?.getItemBySlot(slot)?.takeUnless { it.isEmpty }?.let { GearItem.read(it, slotName) }
        }
        val equipment = items.mapNotNull { item ->
            val slot = item.lore.firstNotNullOfOrNull { equipmentRegex.find(it)?.groupValues?.get(1) }
            slot?.let { GearItem.read(item.stack, it) }
        }
        return listOf(GearItem.read(drill, "DRILL")) + armor + equipment
    }

    /** Gemstones of the [MiningStats.GEM_EQUIPMENT] pieces in the stats menu. */
    private fun readGemFortuneEquipment(items: List<MenuItem>): Set<ShaftGem> =
        MiningStats.GEM_EQUIPMENT.filterKeys { piece -> items.any { piece in it.name } }.values.toSet()

    /** The equipped pet from the stats menu, or null if the menu shows none. */
    private fun readMenuPet(items: List<MenuItem>): Pet? =
        items.firstNotNullOfOrNull { parsePet(it.name) }
            ?: items.firstNotNullOfOrNull { item -> item.lore.firstNotNullOfOrNull(::parsePet) }

    private fun parsePet(text: String): Pet? =
        petRegex.find(text)?.let { Pet(it.groupValues[2], it.groupValues[1].toInt()) }

    /**
     * Reads HOTM perks from the currently visible page and guides the user through the tree.
     * The scan tracks whether both ends of the tree have been reached to avoid missing perks on other pages.
     */
    private fun updateHotm(title: String, items: List<MenuItem>, settled: Boolean) {
        if (title == SKYBLOCK_MENU_TITLE) {
            return guideTo(items, Regex(HOTM_TITLE), "Open your HOTM: type /hotm")
        }
        if (title != HOTM_TITLE) return guide("Open your HOTM: type /hotm")
        if (!settled) return guide("Reading menu...")

        loadout = loadout.copy(perks = loadout.perks + items.mapNotNull(::parsePerk).associateBy { it.name })

        val scrollUp = items.firstOrNull { it.name == "Scroll Up" }?.slot
        val scrollDown = items.firstOrNull { it.name == "Scroll Down" }?.slot
        val hasScroll = scrollUp != null || scrollDown != null
        if (hasScroll && scrollUp == null) sawHotmTop = true
        if (hasScroll && scrollDown == null) sawHotmBottom = true

        val missing = knownPerks - loadout.perks.keys
        when {
            missing.isEmpty() || (sawHotmTop && sawHotmBottom) -> {
                log("Read ${loadout.perks.size} HOTM perks")
                advance()
            }
            !sawHotmTop && scrollUp != null -> guide("Click \"Scroll Up\"", scrollUp)
            scrollDown != null -> guide("Click \"Scroll Down\"", scrollDown)
            else -> guide("Scroll through the whole tree (${missing.size} perks missing)")
        }
    }

    /**
     * Reads mining shard levels from the Attribute Menu, including entries spread across multiple pages.
     * Shards that cannot be found after all available pages have been checked are treated as not syphoned.
     */
    private fun updateShards(title: String, items: List<MenuItem>, settled: Boolean) {
        val skipHint = "Don't care? Type /vexo miningstats skip"
        if (!attributeMenuRegex.matches(title)) {
            return guide("Open your Attribute Menu: type /am\n$skipHint")
        }
        if (!settled) return guide("Reading menu...")

        val found = shards ?: linkedMapOf<String, Int>().also { shards = it }
        for ((shard, attribute) in MiningStats.MINING_SHARDS) {
            val item = items.firstOrNull { item ->
                listOf(shard, attribute).any { it in item.name || item.lore.any { line -> it in line } }
            } ?: continue
            found[shard] = parseShardLevel(item)
        }

        val missing = MiningStats.MINING_SHARDS.keys - found.keys
        if (missing.isEmpty()) {
            log("Shards: " + found.entries.joinToString { "${it.key} ${it.value}" })
            return advance()
        }
        val nextPage = items.firstOrNull { it.name.startsWith("Next Page") }?.slot
        val filter = items.firstOrNull { filterButtonRegex.matches(it.name) }?.slot
        when {
            nextPage != null -> guide("Missing: ${missing.joinToString()}\nClick \"Next Page\" or filter by Mining\n$skipHint", nextPage, filter)
            filter != null -> guide("Missing: ${missing.joinToString()}\nYou can filter the menu by Mining\n$skipHint", filter)
            else -> {
                missing.forEach { found[it] = 0 }
                log("Not syphoned (saved as 0): " + missing.joinToString())
                advance()
            }
        }
    }

    /**
     * @param item The Attribute Menu item of a shard.
     * @return The level from the item name ("Abyssal Miner X") or the lore ("Level: 7", "7/10"), 0 if locked.
     */
    private fun parseShardLevel(item: MenuItem): Int {
        if (item.lore.any(lockedRegex::matches)) return 0
        trailingLevelRegex.find(item.name)?.let { return parseLevel(it.groupValues[1]) }
        val match = item.lore.firstNotNullOfOrNull(loreLevelRegex::matchEntire) ?: return 0
        return parseLevel(match.groupValues[1].ifEmpty { match.groupValues[2] })
    }

    /**
     * Reads the highest corpse milestone: one whose item says it is reached or is a green pane,
     * or the one the looted corpse count gives, whichever is higher.
     */
    private fun updateMilestones(title: String, items: List<MenuItem>, settled: Boolean) {
        if (!corpseMilestonesRegex.matches(title)) {
            return guide("Type /corpsemilestones\nDon't care? Type /vexo miningstats skip")
        }
        if (!settled) return guide("Reading menu...")

        val reached = items.mapNotNull { item ->
            val match = milestoneNameRegex.matchEntire(item.name) ?: return@mapNotNull null
            val green = item.stack.item.toString().startsWith("minecraft:lime_stained_glass")
            if (green || item.lore.any(milestoneReachedRegex::matches)) parseLevel(match.groupValues[1]) else null
        }.maxOrNull() ?: 0
        val looted = items.flatMap { it.lore }.firstNotNullOfOrNull { corpsesLootedRegex.matchEntire(it) }
            ?.groupValues?.get(1)?.replace(",", "")?.toIntOrNull()
        val fromCount = looted?.let { count -> MILESTONE_CORPSES.count { count >= it } } ?: 0

        corpseMilestone = maxOf(reached, fromCount)
        log("Corpse milestone: $corpseMilestone")
        advance()
    }

    /**
     * A blue level means the Blue Cheese Goblin Omelette adds one level on top. Core of the Mountain
     * can't be toggled, so it always counts as enabled.
     *
     * @param item An item of the HOTM menu.
     * @return The perk, or null if [item] is no perk.
     */
    private fun parsePerk(item: MenuItem): HotmPerk? {
        val levelIndex = item.lore.indexOfFirst(perkLevelRegex::matches)
        if (item.name == HOTM_TITLE || (item.name !in knownPerks && levelIndex == -1) || item.lore.isEmpty()) return null

        val match = item.lore.getOrNull(levelIndex)?.let(perkLevelRegex::matchEntire)
        val maxLevel = match?.groupValues?.get(2)?.toIntOrNull()
        if (perkLockedRegex.matches(item.lore.lastOrNull { it.isNotEmpty() }.orEmpty())) return HotmPerk(item.name, maxLevel = maxLevel)

        val bonus = if (match != null && isLevelBlue(item.stack.loreLines()[levelIndex])) 1 else 0
        return HotmPerk(
            name = item.name,
            level = match?.let { it.groupValues[1].toInt() - bonus } ?: 1,
            bonusLevel = bonus,
            maxLevel = maxLevel,
            enabled = item.name == "Core of the Mountain" || item.lore.any(perkEnabledRegex::matches)
        )
    }

    /** @return Whether the "Level" text of [line] is aqua, the color of an omelette-boosted level. */
    private fun isLevelBlue(line: Component): Boolean {
        val aqua = TextColor.fromLegacyFormat(ChatFormatting.AQUA)
        return line.visit<Boolean>({ style, text ->
            if ("Level" in text) Optional.of(style.color == aqua || "§bLevel" in text) else Optional.empty()
        }, Style.EMPTY).let { it.isPresent && it.get() }
    }

    /**
     * Guides to the first item whose name matches [name].
     *
     * @param text The instruction.
     */
    private fun guideTo(items: List<MenuItem>, name: Regex, text: String) {
        val slot = items.firstOrNull { name.matches(it.name) }?.slot
        guide(text, slot)
    }

    private val enchantRegex = Regex(
        "\\b(" + MiningStats.MINING_ENCHANTS.joinToString("|") + """) ([IVX]+)\b"""
    )
    private val fuelTankRegex = Regex("""\b(Mithril-Infused|Titanium-Infused|Gemstone|Perfectly-Cut) Fuel Tank\b""")

    /** Reads the mining enchants from the drill's tooltip. */
    private fun readDrillEnchants(lore: List<String>): Map<String, Int> =
        lore.flatMap { line -> enchantRegex.findAll(line).map { it.groupValues[1] to parseLevel(it.groupValues[2]) } }
            .filter { it.second > 0 }
            .toMap()

    /** @return [text] as a number or Roman numeral, 0 if it is neither. */
    private fun parseLevel(text: String): Int = text.toIntOrNull() ?: run {
        val values = mapOf('I' to 1, 'V' to 5, 'X' to 10)
        text.foldIndexed(0) { i, total, c ->
            val value = values[c] ?: return 0
            val next = text.getOrNull(i + 1)?.let { values[it] } ?: 0
            if (value < next) total - value else total + value
        }
    }

    private fun isDrill(stack: ItemStack): Boolean =
        stack.loreLines().any { drillRegex.containsMatchIn(it.string.removeFormatting().trim()) }

    private fun ItemStack.loreLines(): List<Component> = get(DataComponents.LORE)?.styledLines().orEmpty()

    /**
     * Takes the mayor's bonuses out of [read], so the saved stats never hold them. Cole: Fortunate Festivity and the
     * Fiesta (and Flask) Mining Fortune multiplier, and Packrat's Gemstone Fortune. Jerry: his +10% Cold Resistance.
     *
     * @param read The stats as the menu showed them.
     * @return [read] without the mayor's bonuses, unchanged if neither was in office.
     */
    private fun withoutMayor(read: Map<MiningStat, Double>): Map<MiningStat, Double> {
        val withoutFiesta = if (scannedMayor.hasFiesta) withoutFiesta(read) else read.toMap()
        return if (scannedMayor.hasJerry) withoutJerry(withoutFiesta) else withoutFiesta
    }

    private fun withoutFiesta(read: Map<MiningStat, Double>): Map<MiningStat, Double> {
        val factor = MayorTracker.fortuneFactor(fiesta = true, flask = scannedWithFlask)
        val festivity = MineshaftGuide.fortunateFestivityLevel * MayorTracker.FESTIVITY_FORTUNE_PER_LEVEL
        val packrat = (shards?.get("Packrat") ?: 0) * MayorTracker.PACKRAT_FORTUNE_PER_LEVEL
        val result = read.toMutableMap()
        read[MiningStat.MINING_FORTUNE]?.let { result[MiningStat.MINING_FORTUNE] = it / factor - festivity }
        read[MiningStat.GEMSTONE_FORTUNE]?.let { result[MiningStat.GEMSTONE_FORTUNE] = it - packrat }
        log("Fiesta bonuses taken out: Mining Fortune ${formatValue(read[MiningStat.MINING_FORTUNE] ?: 0.0)} -> " +
            "${formatValue(result[MiningStat.MINING_FORTUNE] ?: 0.0)}, Gemstone Fortune " +
            "${formatValue(read[MiningStat.GEMSTONE_FORTUNE] ?: 0.0)} -> ${formatValue(result[MiningStat.GEMSTONE_FORTUNE] ?: 0.0)}")
        return result
    }

    private fun withoutJerry(read: Map<MiningStat, Double>): Map<MiningStat, Double> {
        val result = read.toMutableMap()
        read[MiningStat.COLD_RESISTANCE]?.let {
            result[MiningStat.COLD_RESISTANCE] = it / MayorTracker.coldResistanceFactor(scannedMayor)
            log("Jerry's bonus taken out: Cold Resistance ${formatValue(it)} -> ${formatValue(result.getValue(MiningStat.COLD_RESISTANCE))}")
        }
        return result
    }

    /**
     * Takes an active lantern out of [read], as the Mineshaft Guide adds the one you place itself. The menu shows its
     * stats with the mayor's multipliers, so those are part of what is taken out.
     *
     * @param read The stats as the menu showed them.
     * @return [read] without the lantern, unchanged if none is active.
     */
    private fun withoutLantern(read: Map<MiningStat, Double>): Map<MiningStat, Double> {
        val lantern = LanternTracker.active?.takeIf { LanternTracker.isActive } ?: return read
        val bonuses = mapOf(
            MiningStat.MINING_SPEED to lantern.speed,
            MiningStat.MINING_FORTUNE to lantern.fortune * MayorTracker.fortuneFactor(scannedMayor.hasFiesta, scannedWithFlask),
            MiningStat.GEMSTONE_SPREAD to lantern.spread,
            MiningStat.COLD_RESISTANCE to lantern.coldResistance * MayorTracker.coldResistanceFactor(scannedMayor)
        )
        modMessage("${lantern.displayName} §7is active, its stats are taken out of the scan.")
        log("Taken out: " + bonuses.entries.joinToString { "${it.key.displayName} ${formatValue(it.value)}" })
        return read.mapValues { (stat, value) -> (value - (bonuses[stat] ?: 0.0)).coerceAtLeast(0.0) }
    }

    /**
     * Takes the active consumable buffs out of [read], the Mineshaft Guide adds them while they are active. Only
     * what the [ConsumableTracker] detects is taken out: the Filet O' Fortune's Mining Fortune and,
     * if read in a Mineshaft, the Chilled Pristine Potato's Pristine.
     *
     * @param read The stats as the menu showed them.
     * @return [read] without the consumables, unchanged if none is active.
     */
    private fun withoutConsumables(read: Map<MiningStat, Double>): Map<MiningStat, Double> {
        val bonuses = mutableMapOf<MiningStat, Double>()
        val names = mutableListOf<String>()
        if (ConsumableTracker.isActive(Consumable.FILET_O_FORTUNE)) {
            bonuses[MiningStat.MINING_FORTUNE] =
                ConsumableTracker.FILET_FORTUNE * MayorTracker.fortuneFactor(scannedMayor.hasFiesta, scannedWithFlask)
            names += Consumable.FILET_O_FORTUNE.displayName
        }
        if (LocationUtils.location == Location.Mineshaft && ConsumableTracker.isActive(Consumable.CHILLED_PRISTINE_POTATO)) {
            bonuses[MiningStat.PRISTINE] = ConsumableTracker.POTATO_PRISTINE
            names += Consumable.CHILLED_PRISTINE_POTATO.displayName
        }
        if (bonuses.isEmpty()) return read

        log("Consumables taken out: " + bonuses.entries.joinToString { "${it.key.displayName} ${formatValue(it.value)}" })
        return read.mapValues { (stat, value) -> (value - (bonuses[stat] ?: 0.0)).coerceAtLeast(0.0) }
    }

    private fun finish() {
        stop()
        if (spawning.stats.isEmpty() && mining.stats.isEmpty()) {
            return modMessage("§cNo mining stats were read, nothing was saved.")
        }
        val spawn = spawning.filledFrom(mining).let { it.copy(stats = withoutMayor(it.stats)) }
        val mine = mining.filledFrom(spawning).let { it.copy(stats = withoutMayor(it.stats)) }
        MiningUtils.saveStats(
            MiningStats(
                playerId = mc.user.profileId.toString(),
                scannedAt = System.currentTimeMillis(),
                spawning = spawn,
                mining = mine,
                shards = shards?.toMap(),
                corpseMilestone = corpseMilestone
            )
        )

        modMessage("§a§lMining scan finished and saved. §7Run it again whenever you change your setup.")
        if (spawning.perks.isNotEmpty() && spawning.perks == mining.perks) {
            modMessage("§eBoth loadouts had the same HOTM tree. §7If that is wrong, the loadout wasn't swapped: scan again.")
        }
        if (mine.pet == null) {
            modMessage("§eNo pet found in §f/stats §efor your Mineshaft loadout, so no Glacite Golem is counted.")
        }
        logSummary(spawn, mine)
    }

    /** Logs everything the scan saved. */
    private fun logSummary(spawn: MiningLoadout, mine: MiningLoadout) {
        log("Mayor: ${scannedMayor.displayName}" + if (scannedWithFlask) " with a Fiesta Flask" else "")
        log("--- Spawning loadout ---")
        logLoadout(spawn)
        log("--- Mineshaft loadout ---")
        logLoadout(mine)
        log("--- Both ---")
        log("Shards: " + (shards?.entries?.joinToString { "${it.key} ${it.value}" } ?: "skipped (counted as 0)"))
        log("Corpse milestone: " + (corpseMilestone?.toString() ?: "skipped (counted as 0)"))
    }

    private fun logLoadout(loadout: MiningLoadout) {
        loadout.stats.forEach { (stat, value) -> log("${stat.displayName}: ${formatValue(value)}") }
        val missingStats = MiningStat.entries - loadout.stats.keys
        if (missingStats.isNotEmpty()) log("Not listed (0 or hidden by the menu): " + missingStats.joinToString { it.displayName })
        log("Drill: ${loadout.drill ?: "unknown"}, fuel tank: ${loadout.fuelTank ?: "none"}")
        log("Enchants: " + loadout.drillEnchants.entries.joinToString { "${it.key} ${it.value}" }.ifEmpty { "none found" })
        log("Pet: " + (loadout.pet?.let { "$it level ${loadout.petLevel}" } ?: "none found"))
        log("Pendant of Divan: " + if (loadout.pendantOfDivan) "equipped" else "not equipped")
        log("Gemstone equipment: " + loadout.gemFortuneEquipment.joinToString { it.displayName }.ifEmpty { "none" })

        val (unlocked, locked) = loadout.perks.values.partition { it.isUnlocked }
        log("HOTM perks: " + unlocked.joinToString { "${it.name} ${it.level + it.bonusLevel}" + if (it.enabled) "" else " (disabled)" }.ifEmpty { "none" })
        if (locked.isNotEmpty()) log("Locked perks: " + locked.joinToString { it.name })
        val missingPerks = knownPerks - loadout.perks.keys
        if (missingPerks.isNotEmpty()) log("HOTM perks not found: " + missingPerks.joinToString())
    }

    private fun formatValue(value: Double): String =
        formatNumber(value, grouping = true, trimZeros = true)
}
