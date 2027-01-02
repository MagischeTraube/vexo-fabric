package xyz.vexo.utils

import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.item.ItemStack

/**
 * A drill, armor or equipment piece as the mining scan saw it.
 *
 * @param slot Where it is worn, named like the slots of the upgrade catalog, e.g. "HELMET" or "DRILL".
 * @param id SkyBlock ID, empty if the item had none (menu copies of items).
 * @param enchants Enchant IDs in lower case to their level.
 * @param drillParts SkyBlock IDs of the drill's engine, fuel tank and upgrade module.
 * @param gems Gemstone slots like "AMBER_1" to the SkyBlock ID of the gem in them.
 * @param unlockedGemSlots Gemstone slots that had to be unlocked and are, like "JADE_0".
 * @param stats Mining stats of the item's tooltip.
 */
data class GearItem(
    val slot: String = "",
    val name: String = "",
    val id: String = "",
    val reforge: String = "",
    val isRecombobulated: Boolean = false,
    val enchants: Map<String, Int> = emptyMap(),
    val drillParts: List<String> = emptyList(),
    val gems: Map<String, String> = emptyMap(),
    val unlockedGemSlots: List<String> = emptyList(),
    val hasPowderCoating: Boolean = false,
    val polarvoidBooks: Int = 0,
    val stats: Map<MiningStat, Double> = emptyMap()
) {
    companion object {
        private val drillPartKeys = listOf("drill_part_engine", "drill_part_fuel_tank", "drill_part_upgrade_module")
        private val gemSlotRegex = Regex("""([A-Z]+)_\d+""")

        fun read(stack: ItemStack, slot: String): GearItem {
            val tag = stack.get(DataComponents.CUSTOM_DATA)?.copyTag() ?: CompoundTag()
            val enchants = tag.getCompoundOrEmpty("enchantments")
            val gems = tag.getCompoundOrEmpty("gems")
            val unlockedSlots = gems.getListOrEmpty("unlocked_slots")
            val lore = stack.get(DataComponents.LORE)?.styledLines().orEmpty()
            return GearItem(
                slot = slot,
                name = stack.hoverName.string.removeFormatting().trim(),
                id = tag.getStringOr("id", ""),
                reforge = tag.getStringOr("modifier", ""),
                isRecombobulated = tag.getIntOr("rarity_upgrades", 0) > 0,
                enchants = enchants.keySet().associateWith { enchants.getIntOr(it, 0) },
                drillParts = drillPartKeys.map { tag.getStringOr(it, "").uppercase() }.filter { it.isNotEmpty() },
                gems = readGems(gems),
                unlockedGemSlots = unlockedSlots.indices.map { unlockedSlots.getStringOr(it, "") },
                hasPowderCoating = tag.getIntOr("divan_powder_coating", 0) > 0,
                polarvoidBooks = tag.getIntOr("polarvoid", 0),
                stats = lore.mapNotNull { MiningStat.parseLine(it.string.removeFormatting().trim().replace("+", "")) }.toMap()
            )
        }

        /** Slots that take several gems, like "MINING_0", name theirs in an own "MINING_0_gem" entry. */
        private fun readGems(gems: CompoundTag): Map<String, String> = gems.keySet().mapNotNull { slot ->
            val slotGem = gemSlotRegex.matchEntire(slot)?.groupValues?.get(1) ?: return@mapNotNull null
            val quality = gems.getString(slot).orElseGet { gems.getCompoundOrEmpty(slot).getStringOr("quality", "") }
            if (quality.isEmpty()) null else slot to "${quality}_${gems.getStringOr("${slot}_gem", slotGem)}_GEM"
        }.toMap()
    }
}
