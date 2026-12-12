package xyz.vexo.utils

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import xyz.vexo.Vexo
import xyz.vexo.events.EventBus
import xyz.vexo.events.impl.PriceDataUpdateEvent

/**
 * Options that decide which price [PriceUtils.getPrice] returns.
 *
 * @param sellOffer Use the Bazaar sell offer price instead of insta sell.
 * @param includeTaxes Subtract AH taxes from the lowest BIN.
 * @param npc Always use the NPC sell price instead of Bazaar/Auction.
 */
data class PriceOptions(
    val sellOffer: Boolean = false,
    val includeTaxes: Boolean = true,
    val npc: Boolean = false
)

object PriceUtils : IInitializable {
    private val gson get() = Vexo.gson
    private val PRICE_DATA_FILE = File(Vexo.configDir, "price_data.json")

    private const val API_URL = "${Vexo.VEXO_API}/prices"

    private var lastFetchTime: Long = 0
    private const val FETCH_INTERVAL_MS = 15 * 60 * 1000L
    private const val FORCE_FETCH_INTERVAL_MS = 5 * 60 * 1000L

    private val cachedBazaarData = ConcurrentHashMap<String, BazaarData>()
    private val cachedAuctionData = ConcurrentHashMap<String, AuctionData>()

    private val fetchMutex = Mutex()

    data class BazaarData(
        val sellOfferPrice: Int? = null,
        val instaSellPrice: Int? = null,
        val npcPrice: Int? = null
    )

    data class AuctionData(
        val lowestBin: Int? = null,
        val npcPrice: Int? = null
    )

    private data class PriceBackup(
        val lastFetchTime: Long,
        val bazaar: Map<String, BazaarData>?,
        val auctions: Map<String, AuctionData>?
    )

    override fun init() {
        loadCachedPriceData()
        EventBus.subscribe(this)

        Vexo.scope.launch {
            safeFetchPrices()
            while (isActive) {
                delay(FETCH_INTERVAL_MS.milliseconds)
                safeFetchPrices()
            }
        }
    }

    /**
     * Forces a price fetch.
     */
    fun forceFetch() {
        val currentTime = System.currentTimeMillis()

        if (currentTime - lastFetchTime < FORCE_FETCH_INTERVAL_MS) return

        Vexo.scope.launch {
            safeFetchPrices()
        }
    }

    /**
     * Safely fetches prices with mutex protection.
     */
    private suspend fun safeFetchPrices() {
        if (!fetchMutex.tryLock()) return

        try {
            fetchPrices()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError(e, this@PriceUtils)
        } finally {
            fetchMutex.unlock()
        }
    }

    /**
     * Fetches the prices from the API.
     */
    private suspend fun fetchPrices() {
        val rootJson = RequestUtils.fetchJsonWithRetry(API_URL, maxRetries = 3)
            ?: return

        if (!rootJson["success"].asBoolean) return

        val data = rootJson.getAsJsonObject("data") ?: return

        val newBazaarData = ConcurrentHashMap<String, BazaarData>()
        val newAuctionData = ConcurrentHashMap<String, AuctionData>()

        // Bazaar
        data.getAsJsonObject("bazaar")?.entrySet()?.forEach { (itemId, element) ->
            val obj = element.asJsonObject
            newBazaarData[itemId] = BazaarData(
                sellOfferPrice = obj.intOrNull("sellOfferPrice"),
                instaSellPrice = obj.intOrNull("instaSellPrice"),
                npcPrice = obj.intOrNull("npcPrice")
            )
        }

        // Auctions
        data.getAsJsonObject("auctions")?.entrySet()?.forEach { (itemId, element) ->
            val obj = element.asJsonObject
            newAuctionData[itemId] = AuctionData(
                lowestBin = obj.intOrNull("lowestBin"),
                npcPrice = obj.intOrNull("npcPrice")
            )
        }

        cachedBazaarData.clear()
        cachedBazaarData.putAll(newBazaarData)

        cachedAuctionData.clear()
        cachedAuctionData.putAll(newAuctionData)

        lastFetchTime = System.currentTimeMillis()

        saveCachedPriceData()
        PriceDataUpdateEvent.postAndCatch()
    }

    private fun JsonObject.intOrNull(key: String): Int? {
        val element: JsonElement = get(key) ?: return null
        return if (element.isJsonNull) null else element.asInt
    }

    /**
     * Gets the price of an item.
     *
     * - With [PriceOptions.npc] the NPC price is always used.
     * - Otherwise Bazaar items use sell-offer or insta-sell, Auction items use the lowest BIN.
     *
     * @param skyblockID The skyblock ID of the item.
     * @param options Decides which price is used.
     * @return The price of the item, or -1 if there is no matching price.
     */
    fun getPrice(skyblockID: String, options: PriceOptions): Int {
        val bazaarItem = cachedBazaarData[skyblockID]
        if (bazaarItem != null) {
            if (options.npc) return bazaarItem.npcPrice ?: -1
            return (if (options.sellOffer) bazaarItem.sellOfferPrice else bazaarItem.instaSellPrice) ?: -1
        }

        val auctionItem = cachedAuctionData[skyblockID] ?: return -1
        if (options.npc) return auctionItem.npcPrice ?: -1

        val bin = auctionItem.lowestBin ?: return -1
        return if (options.includeTaxes) {
            calculateBinAfterTaxes(bin.toDouble()).toInt()
        } else {
            bin
        }
    }

    /**
     * Calculates the price after taxes.
     *
     * @param price The price to calculate.
     * @return The price after taxes.
     */
    private fun calculateBinAfterTaxes(price: Double): Double {
        if (price <= 0) return 0.0

        val startFee = when {
            price > 100_000_000 -> price * 0.025
            price >= 10_000_000 -> price * 0.02
            else -> price * 0.01
        }

        var afterStartFee = price - startFee

        if (price > 1_000_000) {
            val collectTax = afterStartFee * 0.01
            afterStartFee = (afterStartFee - collectTax).coerceAtLeast(1_000_000.0)
        }

        return afterStartFee
    }

    /**
     * Saves the cached price data to a file.
     */
    private suspend fun saveCachedPriceData() = withContext(Dispatchers.IO) {
        try {
            PRICE_DATA_FILE.parentFile?.mkdirs()

            val backup = PriceBackup(
                lastFetchTime = lastFetchTime,
                bazaar = cachedBazaarData.toMap(),
                auctions = cachedAuctionData.toMap()
            )

            PRICE_DATA_FILE.writeText(gson.toJson(backup))
        } catch (e: Exception) {
            logError(e, this@PriceUtils)
        }
    }

    /**
     * Loads the cached price data from a file.
     */
    private fun loadCachedPriceData() {
        if (!PRICE_DATA_FILE.exists()) {
            logInfo("No cached price data found, will fetch on first tick")
            return
        }

        try {
            val type = object : TypeToken<PriceBackup>() {}.type
            val backup: PriceBackup = gson.fromJson(PRICE_DATA_FILE.readText(), type)

            backup.bazaar?.let { cachedBazaarData.putAll(it) }
            backup.auctions?.let { cachedAuctionData.putAll(it) }
            lastFetchTime = backup.lastFetchTime

            val minutesAgo = (System.currentTimeMillis() - lastFetchTime) / (60 * 1000)
            val totalItems = (backup.bazaar?.size ?: 0) + (backup.auctions?.size ?: 0)
            logInfo("Loaded $totalItems cached prices (${minutesAgo}m old)")
        } catch (e: Exception) {
            logError(e, this@PriceUtils)
        }
    }
}
