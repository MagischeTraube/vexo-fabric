package xyz.vexo.features.impl.misc.recipe

import net.minecraft.world.item.ItemStack
import xyz.vexo.Vexo.mc
import xyz.vexo.clickgui.guiScaleFor
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.features.impl.misc.CustomRecipeGui
import xyz.vexo.ui.Canvas
import xyz.vexo.ui.Element
import xyz.vexo.ui.Insets
import xyz.vexo.ui.ScrollArea
import xyz.vexo.ui.Size
import xyz.vexo.ui.Text
import xyz.vexo.ui.TextInput
import xyz.vexo.ui.UiScreen
import xyz.vexo.ui.column
import xyz.vexo.ui.insets
import xyz.vexo.ui.row
import xyz.vexo.ui.stack
import xyz.vexo.ui.units
import xyz.vexo.utils.rarityColor
import xyz.vexo.utils.sendCommand

/**
 * @param initialSearch Text the search field starts with.
 * @param initialScroll How far the list is scrolled at the start.
 */
class RecipeGui(initialSearch: String = "", initialScroll: Float = 0f) : UiScreen("Recipes") {
    override val scale get() = guiScaleFor(WIDTH, HEIGHT)

    private class RecipeItem(val name: String, val itemStack: ItemStack, val id: String, val rarity: String?)

    private val recipes = RecipeRepository.getRecipes()
        .sortedByDescending { it.weight }
        .map { RecipeItem(it.name, RecipeRepository.buildItemStack(it), it.id, it.rarity) }

    private val searchInput = TextInput(initialSearch, "Search recipes...") { showRecipes() }
    private val history = column {
        width = Size.Fill
        height = 112.units
        gap = 3f
    }
    private val recipeList = ScrollArea().apply {
        padding = Insets(right = 10f)
        gap = 4f
    }

    init {
        RecipeSearchHistory.add(initialSearch)
        root.add(column {
            width = WIDTH.units
            height = HEIGHT.units
            padding = insets(16, 12)
            gap = 8f
            background(12, { Theme.glow(140) }, Theme::panelDark)
            +stack {
                width = Size.Fill
                +Text("Recipes", 1.8f, color = Theme::accent)
            }
            +createSearchBar()
            +recipeList
            +history
        })
        showHistory()
        showRecipes()
        recipeList.jumpTo(initialScroll)
    }

    override fun setInitialFocus() = focus(searchInput)

    private fun createSearchBar() = row {
        width = Size.Fill
        height = 28.units
        padding = insets(horizontal = 10)
        background(8) { if (searchInput.focused) Theme.accent() else Theme.inputBackground() }
        onClick = { screen.focus(searchInput) }
        +searchInput
    }

    private fun showRecipes() {
        val search = searchInput.text
        recipeList.clear()
        recipes
            .filter { it.name.contains(search, ignoreCase = true) || it.id.contains(search, ignoreCase = true) }
            .forEach { recipeList.add(createRecipeRow(it)) }
        recipeList.jumpTo(0f)
    }

    private fun createRecipeRow(recipe: RecipeItem) = row {
        width = Size.Fill
        height = 32.units
        padding = insets(horizontal = 8)
        gap = 8f
        background(6) { if (hovered) Theme.cardHover() else Theme.card() }
        onClick = { open(recipe) }
        +ItemIcon(recipe.itemStack)
        +Text(recipe.name, 1.25f, color = { rarityColor(recipe.rarity) }).apply { width = Size.Fill }
    }

    private fun open(recipe: RecipeItem) {
        RecipeSearchHistory.add(searchInput.text)
        CustomRecipeGui.onRecipeOpened(searchInput.text, recipeList.offset)
        sendCommand("viewrecipe ${recipe.id}")
        mc.gui.setScreen(null)
    }

    private fun showHistory() {
        history.clear()
        val searches = RecipeSearchHistory.entries
        if (searches.isEmpty()) return
        history.add(Text("Recent Searches:"))
        searches.forEach { history.add(createHistoryEntry(it)) }
    }

    private fun createHistoryEntry(search: String) = row {
        width = Size.Fill
        height = 17.units
        padding = insets(horizontal = 6)
        background(4) { if (hovered) Theme.cardHover() else Theme.card() }
        onClick = {
            RecipeSearchHistory.add(searchInput.text)
            searchInput.replaceText(search)
            showHistory()
        }
        +Text("• $search", 0.95f)
    }

    private class ItemIcon(private val itemStack: ItemStack) : Element() {
        init {
            width = SIZE.units
            height = SIZE.units
        }

        override fun drawContent(canvas: Canvas) = canvas.item(itemStack, left, top, SIZE)

        private companion object {
            const val SIZE = 16f
        }
    }

    private companion object {
        const val WIDTH = 360f
        const val HEIGHT = 430f
    }
}
