package xyz.vexo.features.impl.misc

import gg.essential.universal.UScreen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.ItemStack
import xyz.vexo.Vexo.mc
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ContainerSlotClickEvent
import xyz.vexo.events.impl.ServerTickEvent
import xyz.vexo.features.Module
import xyz.vexo.features.impl.misc.recipe.RecipeGui
import xyz.vexo.utils.removeFormatting
import xyz.vexo.utils.runAfterClientTicks

object CustomRecipeGui : Module(
    name = "Custom Recipe Gui",
    description = "Replaces the vanilla /recipe command with a custom GUI for browsing and viewing recipes",
    toggled = false
) {
    /** How long the server may take to open the recipe menu after a click in the GUI. */
    private const val OPEN_TIMEOUT_MS = 3_000L

    private const val BACK_BUTTON = "Go Back"
    private const val BACK_TO_SKYBLOCK_MENU = "To SkyBlock Menu"

    private var returnSearch: String? = null
    private var openedAt = 0L

    /** How far the list of that GUI was scrolled. */
    private var returnScroll = 0f

    private var recipeContainerId = -1

    /**
     * Called when a recipe is opened from the GUI.
     *
     * @param search What was in the search field, which "Go Back" puts back.
     * @param scroll How far the list was scrolled, which "Go Back" puts back too.
     */
    fun onRecipeOpened(search: String, scroll: Float) {
        returnSearch = search
        returnScroll = scroll
        openedAt = System.currentTimeMillis()
        recipeContainerId = -1
    }

    @EventHandler
    fun onServerTick(event: ServerTickEvent) {
        if (returnSearch == null) return
        val menu = (mc.gui.screen() as? AbstractContainerScreen<*>)?.menu?.takeIf { it.containerId != 0 }

        if (recipeContainerId == -1) {
            if (menu != null) recipeContainerId = menu.containerId
            else if (System.currentTimeMillis() - openedAt > OPEN_TIMEOUT_MS) returnSearch = null
        } else if (menu?.containerId != recipeContainerId) {
            returnSearch = null
        }
    }

    @EventHandler
    fun onSlotClick(event: ContainerSlotClickEvent) {
        val search = returnSearch ?: return
        val scroll = returnScroll
        if (event.containerId != recipeContainerId) return
        val stack = event.player.containerMenu.slots.getOrNull(event.slotId)?.item ?: return
        if (!isBackToSkyBlockMenu(stack)) return

        event.cancel()
        returnSearch = null
        mc.player?.closeContainer()
        runAfterClientTicks(1) { UScreen.displayScreen(RecipeGui(search, scroll)) }
    }

    private fun isBackToSkyBlockMenu(stack: ItemStack): Boolean {
        if (stack.hoverName.string.removeFormatting().trim() != BACK_BUTTON) return false
        val lore = stack.get(DataComponents.LORE)?.lines().orEmpty()
        return lore.any { it.string.removeFormatting().trim() == BACK_TO_SKYBLOCK_MENU }
    }
}
