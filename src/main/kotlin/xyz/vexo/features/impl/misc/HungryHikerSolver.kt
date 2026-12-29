package xyz.vexo.features.impl.misc

import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ChatMessageEvent
import xyz.vexo.features.Module
import xyz.vexo.utils.modMessage

object HungryHikerSolver : Module(
    name = "Hungry Hiker Solver",
    description = "Tells you which food the Hungry Hiker wants and how much of it",
    toggled = false
) {
    private enum class Food(val hint: String, val displayName: String, val usualAmount: Int) {
        COOKED_PORKCHOP("grilled meat", "Cooked Porkchop", 30),
        APPLE("red and crunchy", "Apple", 20),
        BREAD("made of wheat", "Bread", 25),
        STEAK("from a cow", "Steak", 30),
        MELON("red on the inside", "Melon Slice", 64),
        BAKED_POTATO("cooked potato", "Baked Potato", 30),
        COOKED_CHICKEN("from a fowl", "Cooked Chicken", 30)
    }

    private val hikerRegex = Regex("""^\[NPC] Hungry Hiker: (.+)$""")

    private val amountRegex = Regex("""(\d+)x? of this (?:food|item)""")
    private val fedMessages = listOf("Thanks for the food", "you recently gave me food")

    private var wantedAmount: Int? = null

    override fun onDisable() {
        super.onDisable()
        wantedAmount = null
    }

    @EventHandler
    fun onChat(event: ChatMessageEvent) {
        val line = hikerRegex.find(event.unformattedMessage.trim())?.groupValues?.get(1) ?: return
        if (fedMessages.any { it in line }) {
            wantedAmount = null
            return
        }

        amountRegex.find(line)?.let { wantedAmount = it.groupValues[1].toInt() }
        val food = Food.entries.find { line.contains(it.hint, ignoreCase = true) } ?: return
        modMessage("§eHungry Hiker requires §a${wantedAmount ?: food.usualAmount}x ${food.displayName}§e.")
    }
}
