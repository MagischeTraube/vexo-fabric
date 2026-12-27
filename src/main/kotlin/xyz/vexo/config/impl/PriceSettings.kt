package xyz.vexo.config.impl

import xyz.vexo.config.Setting
import xyz.vexo.config.SettingCategory
import xyz.vexo.utils.BazaarPrice
import xyz.vexo.utils.PriceOptions
import xyz.vexo.utils.PriceSource

/**
 * Every price option of [PriceOptions] as one group of settings. Declare it as a field of a module
 * (`private val prices = PriceSettings()`).
 *
 * @param npcOnlyOption Whether the module offers "NPC Only".
 * @param defaultBazaarPrice Default value for "Bazaar Price".
 * @param defaultIncludeTaxes Default of "Include Taxes".
 * @param defaultSource Default of "Price Source".
 * @param npcOnlyDescription Description of "NPC Only", for modules where it means more than the default text.
 *   Only used with [npcOnlyOption].
 */
class PriceSettings(
    npcOnlyOption: Boolean,
    defaultBazaarPrice: BazaarPrice = BazaarPrice.INSTA_SELL,
    defaultIncludeTaxes: Boolean = true,
    defaultSource: PriceSource = PriceSource.CURRENT,
    npcOnlyDescription: String = "Use NPC sell prices for everything instead of Bazaar / Auction House prices",
) : Iterable<Setting<*>> {

    val npcOnlySetting: BooleanSetting? = if (npcOnlyOption) BooleanSetting("NPC Only", npcOnlyDescription, false) else null

    val bazaarPriceSetting = SelectorSetting(
        "Bazaar Price",
        "Price Bazaar items by Sell Offer or Insta Sell",
        defaultBazaarPrice
    ).apply { dependsOn { !npcOnly } }

    val includeTaxesSetting = BooleanSetting(
        "Include Auction Taxes",
        "Subtract Auction House taxes from lowest BIN prices",
        defaultIncludeTaxes
    ).apply { dependsOn { !npcOnly } }

    val sourceSetting = SelectorSetting(
        "Price Source",
        "Current prices, or the 7 / 14 day average (steadier, harder to manipulate). Falls back to the current " +
            "price when an item has no average. NPC prices are always current",
        defaultSource
    ).apply { dependsOn { !npcOnly } }

    private val all = listOfNotNull(npcOnlySetting, bazaarPriceSetting, includeTaxesSetting, sourceSetting)

    val npcOnly: Boolean get() = npcOnlySetting?.getCurrentValue() ?: false
    val bazaarPrice: BazaarPrice get() = bazaarPriceSetting.getCurrentValue()
    val includeTaxes: Boolean get() = includeTaxesSetting.getCurrentValue()
    val source: PriceSource get() = sourceSetting.getCurrentValue()

    /** The current settings as [PriceOptions] for [xyz.vexo.utils.PriceUtils.getPrice]. */
    val options: PriceOptions
        get() = PriceOptions(
            bazaarPrice = bazaarPrice,
            includeTaxes = includeTaxes,
            npc = npcOnly,
            source = source
        )

    fun category(category: SettingCategory): PriceSettings = apply { all.forEach { it.category(category) } }

    override fun iterator(): Iterator<Setting<*>> = all.iterator()
}
