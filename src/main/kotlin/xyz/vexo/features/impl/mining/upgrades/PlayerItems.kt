package xyz.vexo.features.impl.mining.upgrades

import xyz.vexo.Vexo
import xyz.vexo.Vexo.mc
import xyz.vexo.utils.GearItem
import xyz.vexo.utils.RequestUtils
import xyz.vexo.utils.logError
import xyz.vexo.utils.logInfo

/** An item of the catalog that the player has somewhere, e.g. in the "ender_chest" or the "museum". */
interface StoredItem {
    val id: String?
    val location: String?

    val place get() = if (location == "museum") "Museum" else "In your ${location.orEmpty().replace('_', ' ')}"
}

data class StoredGear(
    override val id: String? = null,
    override val location: String? = null,
    val name: String? = null,
    val reforge: String? = null,
    val recombobulated: Boolean = false,
    val enchants: Map<String, Int>? = null,
    val drillParts: List<String>? = null,
    val gems: Map<String, String>? = null,
    val unlockedGemSlots: List<String>? = null,
    val powderCoating: Boolean = false,
    val polarvoidBooks: Int = 0
) : StoredItem {
    fun toPiece(): Piece? = Piece.of(
        GearItem(
            name = name.orEmpty(),
            id = id.orEmpty(),
            reforge = reforge.orEmpty(),
            isRecombobulated = recombobulated,
            enchants = enchants.orEmpty(),
            drillParts = drillParts.orEmpty(),
            gems = gems.orEmpty(),
            unlockedGemSlots = unlockedGemSlots.orEmpty(),
            hasPowderCoating = powderCoating,
            polarvoidBooks = polarvoidBooks
        )
    )
}

data class StoredAccessory(override val id: String? = null, override val location: String? = null) : StoredItem {
    val isActive get() = location == "talisman_bag" || location == "inventory"
}

data class StoredPet(val id: String? = null, val level: Int = 0, val heldItem: String? = null)

/**
 * What the API's `/mining` found in the player's selected profile. Lists are null if the API does not know them.
 *
 * @param shards Attribute levels by the shard's ID.
 * @param consumed How often permanent buffs like Reaper Peppers were used.
 */
data class PlayerItems(
    val inventoryApi: Boolean = true,
    val gear: List<StoredGear>? = null,
    val accessories: List<StoredAccessory>? = null,
    val pets: List<StoredPet>? = null,
    val deployables: List<StoredAccessory>? = null,
    val shards: Map<String, Int>? = null,
    val consumed: Map<String, Int>? = null
) {
    companion object {
        private const val API = "http://localhost:8080/mining"
        private const val CACHE_MILLIS = 3 * 60 * 1000L

        private var cached: PlayerItems? = null
        private var fetchedAt = 0L

        /** Items of the own account, null if the API can't be reached. */
        suspend fun fetch(): PlayerItems? {
            cached?.takeIf { System.currentTimeMillis() - fetchedAt < CACHE_MILLIS }?.let { return it }
            val response = RequestUtils.fetchJsonWithRetry("$API?uuid=${mc.user.profileId}", maxRetries = 2) ?: return null
            val items = runCatching { Vexo.gson.fromJson(response.getAsJsonObject("data"), PlayerItems::class.java) }
                .onFailure { logError(it, this) }.getOrNull() ?: return null
            logInfo("Found ${items.gear?.size} gear items, ${items.accessories?.size} accessories and ${items.pets?.size} pets for mining")
            cached = items
            fetchedAt = System.currentTimeMillis()
            return items
        }
    }
}
