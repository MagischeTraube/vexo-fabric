package xyz.vexo.commands

import com.github.stivais.commodore.Commodore
import com.github.stivais.commodore.utils.GreedyString
import xyz.vexo.Vexo.mc
import xyz.vexo.features.impl.misc.CustomRecipeGui
import xyz.vexo.features.impl.misc.recipe.RecipeGui
import xyz.vexo.utils.runAfterClientTicks
import xyz.vexo.utils.sendRawCommandToServer

val RecipeCommand = Commodore("recipe") {
    runs {
        if (!CustomRecipeGui.enabled) {
            sendRawCommandToServer("recipe")
            return@runs
        }
        runAfterClientTicks(1) {
            mc.gui.setScreen(RecipeGui())
        }
    }

    runs { itemName: GreedyString ->
        if (!CustomRecipeGui.enabled) {
            sendRawCommandToServer("recipe ${itemName.string}")
            return@runs
        }
        runAfterClientTicks(1) {
            mc.gui.setScreen(RecipeGui(itemName.string))
        }
    }
}