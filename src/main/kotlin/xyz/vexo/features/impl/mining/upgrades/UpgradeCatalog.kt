package xyz.vexo.features.impl.mining.upgrades

import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName
import java.io.File
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import xyz.vexo.Vexo
import xyz.vexo.utils.IInitializable
import xyz.vexo.utils.RequestUtils
import xyz.vexo.utils.logError
import xyz.vexo.utils.logInfo

/** @param first Counts once, however many of the item are used. */
data class StatBonus(
    val stat: String = "",
    val value: Double = 0.0,
    val condition: String? = null,
    val per: String? = null,
    val first: Boolean = false
)

/** Either [coins] or [amount] times the item with this [priceId]. */
data class CostPart(val priceId: String? = null, val amount: Int = 1, val coins: Double = 0.0)

data class GemSlot(val type: String = "", val unlockCost: List<CostPart> = emptyList()) {
    fun accepts(gem: String) = when (type) {
        "UNIVERSAL" -> true
        "MINING" -> gem in MINING_GEMS
        else -> type == gem
    }

    private companion object {
        val MINING_GEMS = setOf("TOPAZ", "AMBER", "JADE")
    }
}

/**
 * An item of the API's `/mining-upgrades`.
 *
 * @param slot Only one entry per slot can be used at a time.
 * @param upgrades IDs of the entries that can be put on this one.
 */
data class CatalogEntry(
    val id: String = "",
    val name: String = "",
    val group: String = "",
    val slot: String = "",
    val rarity: String? = null,
    @SerializedName("item_model") val itemModel: String? = null,
    val material: String? = null,
    @SerializedName("texture_value") val textureValue: String? = null,
    @SerializedName("dyed_color") val dyedColor: Int? = null,
    @SerializedName("has_glint") val hasGlint: Boolean = false,
    val level: Int = 0,
    val maxLevel: Int = 0,
    val maxStack: Int = 1,
    val cost: List<CostPart> = emptyList(),
    val stats: List<StatBonus> = emptyList(),
    val statsByRarity: Map<String, List<StatBonus>> = emptyMap(),
    val coinsByRarity: Map<String, Double> = emptyMap(),
    val upgrades: List<String> = emptyList(),
    val gemstoneSlots: List<GemSlot> = emptyList(),
    val shardsPerLevel: List<Int> = emptyList()
) {
    val isGem get() = group == "gem"
    val isGear get() = group == "drill" || group == "armor" || group == "equipment"

    /** Name of a shard as in the mining scan, e.g. "Bal". */
    val shardName get() = name.removeSuffix(" Shard")

    /** Gemstone of a gem entry, e.g. "TOPAZ". */
    val gem get() = slot.removePrefix("GEMSTONE_SLOT_")

    fun statsOn(rarity: String): List<StatBonus> = stats + statsByRarity[rarity].orEmpty()
}

object UpgradeCatalog : IInitializable {
    private const val API = "http://localhost:8080/mining-upgrades"
    private val cacheFile = File(Vexo.configDir, "mining_upgrades_cache.json")
    private val loading = Mutex()

    /** All entries by ID, empty until they are loaded. */
    @Volatile var entries: Map<String, CatalogEntry> = emptyMap()
        private set

    override fun init() {
        Vexo.scope.launch { load() }
    }

    suspend fun load() = loading.withLock {
        if (entries.isNotEmpty()) return@withLock
        val response = RequestUtils.fetchJsonWithRetry(API)
        entries = response?.let(::parse).orEmpty()
        if (entries.isNotEmpty()) runCatching { cacheFile.writeText(response.toString()) }.onFailure { logError(it, this) }
        else if (cacheFile.exists()) {
            logInfo("The mining upgrades could not be fetched, using the cached ones")
            entries = parse(Vexo.gson.fromJson(cacheFile.readText(), JsonObject::class.java))
        }
    }

    private fun parse(response: JsonObject): Map<String, CatalogEntry> = runCatching {
        val upgrades = response.getAsJsonObject("data").getAsJsonArray("upgrades")
        val version = response.getAsJsonObject("data").get("version")
        logInfo("Loaded ${upgrades.size()} mining upgrades (version $version)")
        upgrades.map { Vexo.gson.fromJson(it, CatalogEntry::class.java) }.associateBy { it.id }
    }.onFailure { logError(it, this) }.getOrDefault(emptyMap())
}
