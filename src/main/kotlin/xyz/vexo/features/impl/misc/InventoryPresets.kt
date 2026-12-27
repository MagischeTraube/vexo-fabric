package xyz.vexo.features.impl.misc

import com.google.gson.JsonObject
import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import xyz.vexo.Vexo
import xyz.vexo.Vexo.mc
import xyz.vexo.config.impl.BooleanSetting
import xyz.vexo.config.impl.ButtonSetting
import xyz.vexo.config.impl.ColorSetting
import xyz.vexo.config.impl.KeybindSetting
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ClientTickEvent
import xyz.vexo.events.impl.ContainerSlotClickEvent
import xyz.vexo.events.impl.GuiRenderEvent
import xyz.vexo.events.impl.KeybindEvent
import xyz.vexo.events.impl.KeybindReleaseEvent
import xyz.vexo.features.Module
import xyz.vexo.features.impl.misc.inventorypresets.InventoryPresetGui
import xyz.vexo.features.impl.misc.inventorypresets.LOADOUT_SLOT_KEYS
import xyz.vexo.features.impl.misc.inventorypresets.NEXT_PAGE_KEY
import xyz.vexo.features.impl.misc.inventorypresets.PREVIOUS_PAGE_KEY
import xyz.vexo.features.impl.misc.inventorypresets.Preset
import xyz.vexo.features.impl.misc.inventorypresets.PresetGroup
import xyz.vexo.features.impl.misc.inventorypresets.adoptLegacySetup
import xyz.vexo.features.impl.misc.inventorypresets.isLegacyFormat
import xyz.vexo.features.impl.misc.inventorypresets.readLegacyLoadoutKeys
import xyz.vexo.mixin.AbstractContainerScreenAccessor
import xyz.vexo.utils.Loadable
import xyz.vexo.utils.Location
import xyz.vexo.utils.LocationUtils
import xyz.vexo.utils.drawLine2D
import xyz.vexo.utils.logError
import xyz.vexo.utils.modMessage
import xyz.vexo.utils.removeFormatting
import java.awt.Color
import java.io.File

private const val SLOT_SIZE = 16

object InventoryPresets : Module(
    name = "Inventory Presets",
    description = "Slot Binding and Loadout keys as presets that you switch by key or area",
    toggled = false
), Loadable {
    private val slotBindingEnabled = BooleanSetting("Slot Binding", "Enable the slot-to-hotbar binding sub-feature", true)
    private val loadoutsEnabled = BooleanSetting("Loadouts", "Enable the Loadouts keybind sub-feature", true)

    private val presetsButton = ButtonSetting("Presets", "Create presets and change what they bind", "Manage") {
        mc.gui.setScreen(InventoryPresetGui(mc.gui.screen()))
    }

    private val bindKey = KeybindSetting("Bind", "Hold over a slot, release over a hotbar slot to pair them")
    private val alwaysShowLines by BooleanSetting("Always Show Lines", "Show pairing lines even when not hovering or holding shift", false)
    private val lineColor = ColorSetting("Line Color", "Color of the pairing lines", Color(99, 102, 241))

    private val configFile = File(Vexo.configDir, "inventorypresets.json")

    val slotBinding = PresetGroup("slot", String::toIntOrNull, ::save)
    val loadouts = PresetGroup("key", { it }, ::save)

    private val activeBinds: Map<Int, Int> get() = slotBinding.active?.binds.orEmpty()
    private var lastLocation = Location.Unknown

    private var dragSourceSlot: Int? = null
    private var loadoutCooldownMs = 0L

    const val HOTBAR_MENU_SLOT_START = 36

    @EventHandler
    fun onKeybind(event: KeybindEvent) {
        if (slotBindingEnabled.getCurrentValue()) {
            handleBindKey(event)
            handleLoadKey(slotBinding, event)
        }
        if (loadoutsEnabled.getCurrentValue()) {
            handleLoadoutKey(event)
            handleLoadKey(loadouts, event)
        }
    }

    @EventHandler
    fun onClientTick(event: ClientTickEvent) {
        val location = LocationUtils.location
        if (location == Location.Unknown || location == lastLocation) return
        lastLocation = location
        if (slotBindingEnabled.getCurrentValue()) loadForLocation(slotBinding, location)
        if (loadoutsEnabled.getCurrentValue()) loadForLocation(loadouts, location)
    }

    private fun <K> loadForLocation(group: PresetGroup<K>, location: Location) {
        val preset = group.all.firstOrNull { it.autoLoad.location == location } ?: return
        if (preset !== group.active) load(group, preset)
    }

    private fun <K> handleLoadKey(group: PresetGroup<K>, event: KeybindEvent) {
        val screen = mc.gui.screen()
        val isTyping = screen != null && (screen !is AbstractContainerScreen<*> || screen.focused is EditBox)
        if (!isTyping) group.nextForKey(event.key.value)?.let { load(group, it) }
    }

    private fun <K> load(group: PresetGroup<K>, preset: Preset<K>) {
        group.activate(preset)
        modMessage("§aLoaded preset ${preset.name}.")
    }

    @EventHandler
    fun onKeybindRelease(event: KeybindReleaseEvent) {
        if (!slotBindingEnabled.getCurrentValue()) return

        val bindKeyCode = bindKey.getCurrentValue()
        if (bindKeyCode == -1 || event.key.value != bindKeyCode) return

        val sourceSlot = dragSourceSlot ?: return
        dragSourceSlot = null

        val targetSlot = hoveredSlot()?.index ?: return
        if (sourceSlot == targetSlot) {
            unbindSlot(sourceSlot)
            return
        }

        val hotbarIndex = targetSlot - HOTBAR_MENU_SLOT_START
        if (hotbarIndex !in 0..8) {
            modMessage("§cRelease the bind key while hovering a hotbar slot.")
            return
        }

        val preset = slotBinding.activeOrNew()
        if (preset.binds[sourceSlot] == hotbarIndex) {
            slotBinding.update { preset.binds.remove(sourceSlot) }
            modMessage("§aUnbound the hovered slot from hotbar slot ${hotbarIndex + 1}.")
            return
        }

        slotBinding.update { preset.binds[sourceSlot] = hotbarIndex }
        modMessage("§aPaired the hovered slot with hotbar slot ${hotbarIndex + 1}.")
    }

    @EventHandler
    fun onSlotClick(event: ContainerSlotClickEvent) {
        if (!slotBindingEnabled.getCurrentValue()) return
        if (event.input != ContainerInput.QUICK_MOVE) return

        val menu = (mc.gui.screen() as? InventoryScreen)?.menu ?: return

        activeBinds[event.slotId]?.let { hotbarIndex ->
            event.cancel()
            swapWithHotbarSlot(menu, event.slotId, hotbarIndex)
            return
        }

        val hotbarIndex = event.slotId - HOTBAR_MENU_SLOT_START
        if (hotbarIndex !in 0..8) return
        val partnerSlot = activeBinds.entries.firstOrNull { it.value == hotbarIndex }?.key ?: return

        event.cancel()
        swapWithHotbarSlot(menu, partnerSlot, hotbarIndex)
    }

    @EventHandler
    fun onRender(event: GuiRenderEvent) {
        if (!slotBindingEnabled.getCurrentValue()) return
        val screen = event.screen as? InventoryScreen ?: return
        val accessor = screen as AbstractContainerScreenAccessor
        val color = lineColor.getRGBA()

        for ((partnerSlot, hotbarIndex) in visiblePairs()) {
            val hotbar = screen.menu.slots.getOrNull(HOTBAR_MENU_SLOT_START + hotbarIndex) ?: continue
            val partner = screen.menu.slots.getOrNull(partnerSlot) ?: continue
            drawLine2D(
                event.context,
                centerX(accessor, partner), centerY(accessor, partner),
                centerX(accessor, hotbar), centerY(accessor, hotbar),
                color, 2f
            )
        }

        val source = dragSourceSlot?.let { screen.menu.slots.getOrNull(it) } ?: return
        drawLine2D(
            event.context,
            centerX(accessor, source), centerY(accessor, source),
            event.mouseX.toFloat(), event.mouseY.toFloat(),
            color, 2f
        )
    }

    private fun handleBindKey(event: KeybindEvent) {
        val bindKeyCode = bindKey.getCurrentValue()
        if (bindKeyCode == -1 || event.key.value != bindKeyCode) return
        dragSourceSlot = hoveredSlot()?.index
    }

    private fun handleLoadoutKey(event: KeybindEvent) {
        val screen = mc.gui.screen() as? AbstractContainerScreen<*> ?: return
        if (!screen.title.string.removeFormatting().contains("Loadouts")) return

        val now = System.currentTimeMillis()
        if (now < loadoutCooldownMs) return

        val action = loadouts.active?.binds?.entries?.firstOrNull { it.value == event.key.value }?.key ?: return
        val menu = screen.menu
        val player = mc.player ?: return

        when (action) {
            NEXT_PAGE_KEY -> {
                val slot = findByName(menu, "Next Page") ?: return
                loadoutCooldownMs = now + 200L
                leftClick(menu.containerId, slot, player)
            }
            PREVIOUS_PAGE_KEY -> {
                val slot = findByName(menu, "Previous Page") ?: return
                loadoutCooldownMs = now + 200L
                leftClick(menu.containerId, slot, player)
            }
            else -> {
                val index = LOADOUT_SLOT_KEYS.indexOf(action)
                val target = collectLoadoutSlots(menu).getOrNull(index) ?: run {
                    modMessage("§cNo loadout at position ${index + 1}.")
                    return
                }
                if (isEmptyLoadout(target.item)) {
                    modMessage("§cLoadout ${index + 1} is empty.")
                    return
                }

                loadoutCooldownMs = now + 200L
                leftClick(menu.containerId, target.index, player)
            }
        }
    }

    private fun unbindSlot(slotIndex: Int) {
        val binds = activeBinds
        if (slotIndex in binds) {
            removeBinds(setOf(slotIndex))
            modMessage("§aUnbound the hovered slot.")
            return
        }

        val hotbarIndex = slotIndex - HOTBAR_MENU_SLOT_START
        val partners = binds.filterValues { it == hotbarIndex }.keys
        if (hotbarIndex !in 0..8 || partners.isEmpty()) {
            modMessage("§cThe hovered slot isn't bound.")
            return
        }

        removeBinds(partners)
        modMessage("§aUnbound ${partners.size} slot(s) from hotbar slot ${hotbarIndex + 1}.")
    }

    private fun removeBinds(slots: Set<Int>) = slotBinding.update { slotBinding.active?.binds?.keys?.removeAll(slots) }

    private fun visiblePairs(): List<Pair<Int, Int>> {
        if (alwaysShowLines || shiftDown() || bindKeyDown()) return activeBinds.toList()

        val hoveredSlotIndex = hoveredSlot()?.index ?: return emptyList()
        val pairsFromHoveredSlot = activeBinds[hoveredSlotIndex]?.let { listOf(hoveredSlotIndex to it) }.orEmpty()

        val hoveredHotbarIndex = hoveredSlotIndex - HOTBAR_MENU_SLOT_START
        if (hoveredHotbarIndex !in 0..8) return pairsFromHoveredSlot
        return pairsFromHoveredSlot + activeBinds.filterValues { it == hoveredHotbarIndex }.map { it.key to it.value }
    }

    private fun centerX(accessor: AbstractContainerScreenAccessor, slot: Slot): Float =
        (accessor.vexoLeftPos() + slot.x + SLOT_SIZE / 2).toFloat()

    private fun centerY(accessor: AbstractContainerScreenAccessor, slot: Slot): Float =
        (accessor.vexoTopPos() + slot.y + SLOT_SIZE / 2).toFloat()

    private fun hoveredSlot(): Slot? =
        (mc.gui.screen() as? InventoryScreen as? AbstractContainerScreenAccessor)?.vexoHoveredSlot()

    private fun shiftDown(): Boolean =
        InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) ||
            InputConstants.isKeyDown(InputConstants.KEY_RSHIFT)

    private fun bindKeyDown(): Boolean {
        val bindKeyCode = bindKey.getCurrentValue()
        return bindKeyCode != -1 && InputConstants.isKeyDown(bindKeyCode)
    }

    private fun swapWithHotbarSlot(menu: AbstractContainerMenu, menuSlot: Int, hotbarIndex: Int) {
        val player = mc.player ?: return
        mc.execute {
            ContainerSlotClickEvent.bypass = true
            try {
                mc.gameMode?.handleContainerInput(menu.containerId, menuSlot, hotbarIndex, ContainerInput.SWAP, player)
            } finally {
                ContainerSlotClickEvent.bypass = false
            }
        }
    }

    private fun leftClick(containerId: Int, slotIndex: Int, player: Player) {
        mc.gameMode?.handleContainerInput(containerId, slotIndex, 0, ContainerInput.PICKUP, player)
    }

    private fun collectLoadoutSlots(menu: AbstractContainerMenu) =
        menu.slots
            .filter { it.index < menu.slots.size - 36 && it.hasItem() && isLoadout(it.item) }
            .sortedBy { it.index }

    private fun isLoadout(stack: ItemStack): Boolean = "click to edit" in loreOf(stack)

    private fun isEmptyLoadout(stack: ItemStack): Boolean {
        val lore = loreOf(stack)
        return "must customize" in lore || "click to equip" !in lore
    }

    private fun findByName(menu: AbstractContainerMenu, name: String): Int? =
        menu.slots.firstOrNull {
            it.hasItem() && it.item.hoverName.string.removeFormatting().contains(name, ignoreCase = true)
        }?.index

    private fun loreOf(stack: ItemStack): String =
        stack.get(DataComponents.LORE)?.styledLines()
            ?.joinToString("\n") { it.string.removeFormatting() }
            ?.lowercase()
            .orEmpty()

    override fun load() {
        try {
            val saved = readJson(configFile)
            val savedSlotBinding = saved?.getAsJsonObject("slotBinding")
            savedSlotBinding?.let(slotBinding::load)
            saved?.getAsJsonObject("loadouts")?.let(loadouts::load)

            if (isLegacyFormat(savedSlotBinding)) {
                val legacyBinds = savedSlotBinding?.getAsJsonObject("binds")?.let(slotBinding::parseBinds).orEmpty()
                val legacyLoadoutKeys = readLegacyLoadoutKeys(readJson(File(Vexo.configDir, "config.json")))
                slotBinding.adoptLegacySetup(legacyBinds)
                loadouts.adoptLegacySetup(legacyLoadoutKeys)
                save()
            }
        } catch (e: Exception) {
            logError(e, this)
        }
    }

    private fun readJson(file: File): JsonObject? =
        if (file.exists()) Vexo.gson.fromJson(file.readText(), JsonObject::class.java) else null

    private fun save() {
        try {
            val root = JsonObject()
            root.add("slotBinding", slotBinding.toJson())
            root.add("loadouts", loadouts.toJson())
            configFile.writeText(Vexo.gson.toJson(root))
        } catch (e: Exception) {
            logError(e, this)
        }
    }
}
