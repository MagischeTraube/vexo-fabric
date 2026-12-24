package xyz.vexo.utils

import com.google.gson.JsonObject
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import xyz.vexo.Vexo

enum class MayorState(val displayName: String) {
    JERRY("Jerry"),
    COLE_FIESTA("Cole with Mining Fiesta"),
    /** Jerry as mayor with Cole perks. [MayorTracker] never detects it, it can only be chosen by hand. */
    JERRY_COLE_FIESTA("Jerry and Cole with Mining Fiesta"),
    NONE("Neither Jerry nor Cole with Mining Fiesta");

    /** Whether Jerry's +10% applies. */
    val hasJerry: Boolean get() = this == JERRY || this == JERRY_COLE_FIESTA

    /** Whether Cole's Mining Fiesta applies. */
    val hasFiesta: Boolean get() = this == COLE_FIESTA || this == JERRY_COLE_FIESTA
}

/** Current SkyBlock mayor and the perks that matter for the mods calculations, fetched from the API once per hour. */
object MayorTracker : IInitializable {
    private val FETCH_INTERVAL = 1.hours
    private const val JERRY = "Jerry"
    private const val COLE = "Cole"
    private const val MINING_FIESTA = "Mining Fiesta"

    /** State of the last successful fetch; [MayorState.NONE] until the first one succeeded. */
    @Volatile
    var state: MayorState = MayorState.NONE
        private set

    /** Mining Fiesta: +25% Mining Fortune and Glossy Gemstone / Refined Mineral drops while Cole is in office. */
    const val FIESTA_FORTUNE = 0.25

    /** Fiesta Flask: another +25% Mining Fortune and +100% Glossy / Refined Mineral chance, needs the Fiesta. */
    const val FLASK_FORTUNE = 0.25
    const val FLASK_DROP_CHANCE = 1.0

    /** Fortunate Festivity (Carnival shop): +5 Mining Fortune per level during the Fiesta. */
    const val FESTIVITY_FORTUNE_PER_LEVEL = 5.0

    /** Packrat shard (Fiesta Fortune): +5 Gemstone Fortune per level during the Fiesta. */
    const val PACKRAT_FORTUNE_PER_LEVEL = 5.0

    /** Jerry's perk: +10% (additive) to Combat and Miscellaneous stats, which includes Cold Resistance. */
    private const val JERRY_COLD_RESISTANCE_FACTOR = 1.10

    /** What Cold Resistance is multiplied by while [mayor] is in office. */
    fun coldResistanceFactor(mayor: MayorState): Double =
        if (mayor.hasJerry) JERRY_COLD_RESISTANCE_FACTOR else 1.0

    override fun init() {
        Vexo.scope.launch {
            while (isActive) {
                fetch()
                delay(FETCH_INTERVAL)
            }
        }
    }

    /** Fetches the mayor right now and prints the result in chat (`/vexo mayor`). */
    fun update() {
        modMessage("Updating mayor...")
        Vexo.scope.launch {
            if (fetch()) modMessage("§7Mayor: §e${state.displayName}")
            else modMessage("§cFailed to update the mayor.")
        }
    }

    /**
     * Fetches the mayor from the API. On failure the previous state is kept.
     *
     * @return Whether the mayor was fetched successfully.
     */
    private suspend fun fetch(): Boolean {
        try {
            val root = RequestUtils.fetchJsonWithRetry("${Vexo.VEXO_API}/mayor") ?: return false
            if (root["success"]?.asBoolean != true) return false
            state = parse(root.getAsJsonObject("data"))
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError(e, this)
            return false
        }
    }

    private fun parse(json: JsonObject): MayorState {
        val mayor = json.getAsJsonObject("mayor")
        val mayorName = mayor["name"].asString
        val minister = json["minister"]?.takeIf { it.isJsonObject }?.asJsonObject

        val colePerks = when (COLE) {
            mayorName -> mayor.getAsJsonArray("perks")?.map { it.asJsonObject }.orEmpty()
            minister?.get("name")?.asString -> listOfNotNull(minister.get("perk")?.takeIf { it.isJsonObject }?.asJsonObject)
            else -> emptyList()
        }
        return when {
            mayorName == JERRY -> MayorState.JERRY
            colePerks.any { it["name"].asString == MINING_FIESTA } -> MayorState.COLE_FIESTA
            else -> MayorState.NONE
        }
    }

    /** Whether a Fiesta Flask is active on the player right now, as tracked by the [ConsumableTracker]. */
    fun isFiestaFlaskActive(): Boolean = ConsumableTracker.isFlaskActive

    /** Mining Fortune multiplier of the Fiesta and the Flask (they add up: 1.25 or 1.5). */
    fun fortuneFactor(fiesta: Boolean, flask: Boolean): Double =
        1 + (if (fiesta) FIESTA_FORTUNE else 0.0) + (if (fiesta && flask) FLASK_FORTUNE else 0.0)
}
