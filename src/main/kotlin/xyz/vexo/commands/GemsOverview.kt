package xyz.vexo.commands

import java.util.Locale
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.network.chat.Style
import xyz.vexo.Vexo.mc
import xyz.vexo.utils.BazaarPrice
import xyz.vexo.utils.GemTier
import xyz.vexo.utils.GemstonePrices
import xyz.vexo.utils.PriceOptions
import xyz.vexo.utils.PriceUtils
import xyz.vexo.utils.ShaftGem
import xyz.vexo.utils.modMessage

/**
 * One way to sell a gem.
 *
 * @param label Tier and sell method.
 * @param unitPrice Coins for one item.
 * @param value Coins for the gems that make up one Flawless, so all ways are comparable.
 */
private data class SellOption(val label: String, val unitPrice: Double, val value: Double)

private val TIERS = listOf(GemTier.FINE, GemTier.FLAWLESS)

/** Chat color of the gem, as in game. */
private val ShaftGem.color: String
    get() = when (this) {
        ShaftGem.RUBY -> "§c"
        ShaftGem.AMBER -> "§6"
        ShaftGem.SAPPHIRE -> "§b"
        ShaftGem.JADE -> "§a"
        ShaftGem.AMETHYST -> "§5"
        ShaftGem.TOPAZ -> "§e"
        ShaftGem.JASPER -> "§d"
        ShaftGem.OPAL -> "§f"
        ShaftGem.AQUAMARINE -> "§3"
        ShaftGem.CITRINE -> "§4"
        ShaftGem.ONYX -> "§8"
        ShaftGem.PERIDOT -> "§2"
    }

fun showGemPrices() {
    PriceUtils.forceFetch()

    val gems = ShaftGem.entries
        .map { it to sellOptions(it) }
        .filter { (_, options) -> options.isNotEmpty() }
        .sortedByDescending { (_, options) -> options.first().value }

    if (gems.isEmpty()) {
        modMessage("§cNo gemstone prices yet, try again in a moment.")
        return
    }

    modMessage("§eBest way to sell gemstones §7(coins per Flawless worth of gems, hover for all prices)")
    gems.forEach { (gem, options) ->
        val best = options.first()
        val line = Component.literal(" ${gem.color}${gem.displayName}§7: §f${best.label} §8- §6${coins(best.value)}")
            .withStyle(Style.EMPTY.withHoverEvent(HoverEvent.ShowText(Component.literal(tooltip(gem, options)))))
        mc.execute { mc.gui.hud.chat.addClientSystemMessage(line) }
    }
}

/** All ways to sell [gem] with a known price, highest value first. */
private fun sellOptions(gem: ShaftGem): List<SellOption> {
    val flawless = GemTier.FLAWLESS.roughValue

    val bazaar = TIERS.flatMap { tier ->
        BazaarPrice.entries.mapNotNull { method ->
            val price = GemstonePrices.bazaarSell(tier.itemId(gem), PriceOptions(bazaarPrice = method))
            if (price <= 0) return@mapNotNull null
            SellOption("${tier.displayName} ${method.displayName}", price, price / tier.roughValue * flawless)
        }
    }

    val npcPerRough = TIERS.maxOf { GemstonePrices.npcSell(it.itemId(gem)) / it.roughValue }
    val npc = SellOption("NPC (any tier)", npcPerRough * flawless, npcPerRough * flawless).takeIf { npcPerRough > 0 }

    return (bazaar + listOfNotNull(npc)).sortedByDescending { it.value }
}

private fun tooltip(gem: ShaftGem, options: List<SellOption>): String = buildString {
    append("${gem.color}§l${gem.displayName} Gemstone §7(per Flawless worth)")
    options.forEachIndexed { index, option ->
        val color = if (index == 0) "§a" else "§f"
        append("\n$color${index + 1}. ${option.label}§7: §6${coins(option.value)}")
        if (!option.label.startsWith("NPC")) append(" §8(${coins(option.unitPrice)} each)")
    }
}

private fun coins(value: Double): String = when {
    value >= 1_000_000 -> String.format(Locale.US, "%.2fM", value / 1_000_000)
    value >= 1_000 -> String.format(Locale.US, "%.1fk", value / 1_000)
    else -> String.format(Locale.US, "%.0f", value)
}
