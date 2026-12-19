package xyz.vexo.utils

import xyz.vexo.config.impl.SelectorOption

/**
 * Gemstones that have their own Glacite Mineshaft.
 *
 * @param strength Block strength of the gem block.
 * @param breakingPower Breaking Power of the gem block; sets its Glossy Gemstone chance.
 */
enum class ShaftGem(
    override val displayName: String,
    val strength: Int,
    val breakingPower: Int
) : SelectorOption {
    JASPER("Jasper", 4000, 9),
    ONYX("Onyx", 4000, 9),
    PERIDOT("Peridot", 4000, 9),
    CITRINE("Citrine", 4000, 9),
    AQUAMARINE("Aquamarine", 4000, 9),
    TOPAZ("Topaz", 3500, 8),
    AMBER("Amber", 3000, 7),
    SAPPHIRE("Sapphire", 3000, 7),
    AMETHYST("Amethyst", 3000, 7),
    JADE("Jade", 3000, 7),
    OPAL("Opal", 3000, 7),
    RUBY("Ruby", 2500, 6);

    companion object {
        fun fromName(name: String): ShaftGem? = entries.firstOrNull { it.displayName.equals(name, ignoreCase = true) }
    }
}

/**
 * Gems found in the Glacite Tunnels, where Mineshafts spawn (Jasper and Opal only exist inside shafts).
 *
 * @param gem The gem.
 * @param blockQuality How much one block lowers the Glacite Mineshaft pity counter.
 */
enum class TunnelGem(val gem: ShaftGem, val blockQuality: Int) : SelectorOption {
    ONYX(ShaftGem.ONYX, 10),
    PERIDOT(ShaftGem.PERIDOT, 10),
    CITRINE(ShaftGem.CITRINE, 10),
    AQUAMARINE(ShaftGem.AQUAMARINE, 10),
    TOPAZ(ShaftGem.TOPAZ, 8),
    AMBER(ShaftGem.AMBER, 8),
    SAPPHIRE(ShaftGem.SAPPHIRE, 8),
    AMETHYST(ShaftGem.AMETHYST, 8),
    JADE(ShaftGem.JADE, 8),
    RUBY(ShaftGem.RUBY, 8);

    override val displayName: String get() = gem.displayName
}
