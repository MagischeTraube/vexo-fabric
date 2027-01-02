package xyz.vexo.utils

import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import xyz.vexo.Vexo
import xyz.vexo.config.impl.SelectorOption
import xyz.vexo.events.EventBus
import xyz.vexo.events.impl.PriceDataUpdateEvent

/**
 * Which price snapshot [PriceUtils.getPrice] reads from.
 *
 * @param endpoint API path of the snapshot, relative to [Vexo.VEXO_API].
 */
enum class PriceSource(override val displayName: String, val endpoint: String) : SelectorOption {
    CURRENT("Current", "/prices"),
    AVERAGE_7D("7 Day Average", "/prices/7dayaverage"),
    AVERAGE_14D("14 Day Average", "/prices/14dayaverage")
}

enum class BazaarPrice(override val displayName: String) : SelectorOption {
    SELL_OFFER("Sell Offer"),
    INSTA_SELL("Insta Sell")
}

/**
 * Options that decide which price [PriceUtils.getPrice] returns.
 *
 * @param bazaarPrice Use Sell Offer or Insta Sell price for Bazaar items.
 * @param includeTaxes Subtract AH taxes from the lowest BIN.
 * @param npc Always use the NPC sell price instead of Bazaar/Auction.
 * @param source Use the current price or the 7/14 day average.
 */
data class PriceOptions(
    val bazaarPrice: BazaarPrice = BazaarPrice.INSTA_SELL,
    val includeTaxes: Boolean = true,
    val npc: Boolean = false,
    val source: PriceSource = PriceSource.CURRENT
)

object PriceUtils : IInitializable {
    private val gson get() = Vexo.gson
    private val PRICE_DATA_FILE = File(Vexo.configDir, "price_data.json")

    private var lastFetchTime: Long = 0
    private const val FETCH_INTERVAL_MS = 15 * 60 * 1000L
    private const val FORCE_FETCH_INTERVAL_MS = 5 * 60 * 1000L

    private data class PriceSnapshot(
        val bazaar: Map<String, BazaarData> = emptyMap(),
        val auctions: Map<String, AuctionData> = emptyMap()
    )

    private val snapshots = ConcurrentHashMap<PriceSource, PriceSnapshot>()

    private val loadedThisSession = ConcurrentHashMap.newKeySet<PriceSource>()

    private val fetchMutex = Mutex()

    data class BazaarData(
        val sellOfferPrice: Long? = null,
        val instaSellPrice: Long? = null,
        val npcPrice: Long? = null
    )

    data class AuctionData(
        val lowestBin: Long? = null,
        val npcPrice: Long? = null
    )

    private data class PriceBackup(
        val lastFetchTime: Long,
        val snapshots: Map<PriceSource, PriceSnapshot>?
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
     *
     * The current prices are fetched every cycle. The 7/14 day averages are only
     * fetched once per session (retried in the next cycle if the first attempt failed).
     */
    private suspend fun fetchPrices() {
        if (!fetchSnapshot(PriceSource.CURRENT)) return

        PriceSource.entries
            .filter { it != PriceSource.CURRENT && it !in loadedThisSession }
            .forEach { source ->
                if (fetchSnapshot(source)) loadedThisSession.add(source)
            }

        lastFetchTime = System.currentTimeMillis()

        saveCachedPriceData()
        PriceDataUpdateEvent.postAndCatch()
    }

    /**
     * Fetches one snapshot and stores it. On failure the previous snapshot is kept.
     *
     * @param source The price source to fetch.
     * @return Whether the snapshot was fetched successfully.
     */
    private suspend fun fetchSnapshot(source: PriceSource): Boolean {
        try {
            val rootJson = RequestUtils.fetchJsonWithRetry("${Vexo.VEXO_API}${source.endpoint}", maxRetries = 3)
                ?: return false
            if (rootJson["success"]?.asBoolean != true) return false
            val data = rootJson.getAsJsonObject("data") ?: return false

            snapshots[source] = parseSnapshot(data)
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError(e, this@PriceUtils)
            return false
        }
    }

    private fun parseSnapshot(data: JsonObject): PriceSnapshot {
        val bazaar = data.getAsJsonObject("bazaar")?.entrySet()?.associate { (itemId, element) ->
            val obj = element.asJsonObject
            itemId to BazaarData(
                sellOfferPrice = obj.longOrNull("sellOfferPrice"),
                instaSellPrice = obj.longOrNull("instaSellPrice"),
                npcPrice = obj.longOrNull("npcPrice")
            )
        }.orEmpty()
        val auctions = data.getAsJsonObject("auctions")?.entrySet()?.associate { (itemId, element) ->
            val obj = element.asJsonObject
            itemId to AuctionData(lowestBin = obj.longOrNull("lowestBin"), npcPrice = obj.longOrNull("npcPrice"))
        }.orEmpty()
        return PriceSnapshot(bazaar, auctions)
    }

    private fun JsonObject.longOrNull(key: String): Long? {
        val element = get(key) ?: return null
        return if (element.isJsonNull) null else element.asLong
    }

    /**
     * Gets the price of an item.
     *
     * @param skyblockID The skyblock ID of the item.
     * @param options Decides which price is used.
     * @return The price of the item, or -1 if there is no matching price.
     */
    fun getPrice(skyblockID: String, options: PriceOptions): Long {
        val current = snapshots[PriceSource.CURRENT] ?: return -1
        val selected = snapshots[options.source]

        val bazaarItem = current.bazaar[skyblockID]
        if (bazaarItem != null) {
            if (options.npc) return bazaarItem.npcPrice ?: -1
            fun BazaarData.price() =
                if (options.bazaarPrice == BazaarPrice.SELL_OFFER) sellOfferPrice else instaSellPrice
            val selectedPrice = selected?.bazaar?.get(skyblockID)?.price()?.takeIf { it > 0 }
            return selectedPrice ?: bazaarItem.price() ?: -1
        }

        val auctionItem = current.auctions[skyblockID] ?: return -1
        if (options.npc) return auctionItem.npcPrice ?: -1

        val selectedBin = selected?.auctions?.get(skyblockID)?.lowestBin?.takeIf { it > 0 }
        val bin = selectedBin ?: auctionItem.lowestBin ?: return -1
        return if (options.includeTaxes) {
            calculateBinAfterTaxes(bin.toDouble()).toLong()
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
                snapshots = snapshots.toMap()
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

            val loaded = backup.snapshots ?: return
            snapshots.putAll(loaded)
            lastFetchTime = backup.lastFetchTime

            val minutesAgo = (System.currentTimeMillis() - lastFetchTime) / (60 * 1000)
            val current = snapshots[PriceSource.CURRENT]
            val totalItems = (current?.bazaar?.size ?: 0) + (current?.auctions?.size ?: 0)
            logInfo("Loaded $totalItems cached prices (${minutesAgo}m old)")
        } catch (e: Exception) {
            logError(e, this@PriceUtils)
        }
    }
}
