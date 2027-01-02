package xyz.vexo

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlin.coroutines.EmptyCoroutineContext
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.loader.api.metadata.ModMetadata
import net.fabricmc.loader.api.Version
import net.minecraft.client.Minecraft
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import xyz.vexo.commands.*
import xyz.vexo.clickgui.GuiPrefs
import xyz.vexo.events.EventDispatcher
import xyz.vexo.events.EventBus
import xyz.vexo.config.ConfigManager
import xyz.vexo.features.ModuleManager
import xyz.vexo.features.impl.chat.*
import xyz.vexo.features.impl.chat.filter.ChatFilter
import xyz.vexo.features.impl.chat.rules.CustomFilterRules
import xyz.vexo.features.impl.dungeons.*
import xyz.vexo.features.impl.kuudra.*
import xyz.vexo.features.impl.misc.*
import xyz.vexo.features.impl.mining.*
import xyz.vexo.features.impl.slayer.*
import xyz.vexo.utils.*
import xyz.vexo.features.impl.mining.upgrades.UpgradeCatalog
import xyz.vexo.features.impl.misc.recipe.RecipeRepository
import xyz.vexo.features.impl.misc.reminders.Reminders


object Vexo : ClientModInitializer {
	const val MOD_ID = "vexo"
	const val VEXO_API = "https://api.infm7.xyz"

	private val metadata: ModMetadata by lazy {
		FabricLoader.getInstance().getModContainer(MOD_ID).orElseThrow().metadata
	}
	val version: Version by lazy { metadata.version }

	val configDir: File =
		FabricLoader.getInstance().configDir.resolve(MOD_ID).toFile().apply {
			if (!exists()) mkdirs()
		}

	val gson: Gson = GsonBuilder()
		.setPrettyPrinting()
		.create()

	@JvmStatic
	val mc: Minecraft = Minecraft.getInstance()

	val logger: Logger = LoggerFactory.getLogger("Vexo")

	val scope = CoroutineScope(SupervisorJob() + EmptyCoroutineContext)

	override fun onInitializeClient() {
		arrayOf(
			EventDispatcher, PriceUtils, MayorTracker, RecipeRepository, UpgradeCatalog
		).forEach { it.init() }

		ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
			arrayOf(
				VexoCommand,
				RecipeCommand,

				TyfrCommand, KuudraStatsCommand, deezNutsCommand, RewarpCommand,

				entranceCommand,
				f1Command, f2Command, f3Command, f4Command, f5Command, f6Command, f7Command,
				m1Command, m2Command, m3Command, m4Command, m5Command, m6Command, m7Command,
				t1Command, t2Command, t3Command, t4Command, t5Command
			).forEach { commodore -> commodore.register(dispatcher) }
		}

		arrayOf(
			CommissionUtils, ConsumableTracker, DungeonScore, DungeonUtils, DwarvenEventTracker, FossilData, LanternTracker, LocationUtils, MineshaftUtils, MiningUtils,
			PartyUtils, RewarpCommandQueue, SplitsManager, TyfrTrigger
		).forEach { EventBus.subscribe(it) }

		arrayOf(
			// dungeons
			CrystalPickupAlert, DungeonPartyFinder, DungeonProfitTracker, DungeonRequeue, HealerP5LeapAlert,
			DungeonSplits, PadTimer, ParticleHider, PositionalMessages, RagAxeNow, StormPillarTimer,

			// kuudra
			AutoKuudraRequeue, BackboneAlert, ChestTracker, EatenTimer, KuudraPartyFinderInfo, KuudraProfitTracker,
			KuudraSplits, SoloDetector,

			// mining
			CommissionHighlight, CommissionOverlay, CommissionWaypoints, DrillFuelAlert, FossilHighlight, LanternAlert, LoadoutSwapReminder, MineshaftGuide,
			MineshaftMiningProfitTracker, MiningConsumableTimer, TitaniumHighlight,

			// slayer
			GummyPolarBearTimer, SlayerHelper,

			// misc
			AutoRejoin, FireVeilOverlay, HungryHikerSolver, InventoryPresets, CustomRecipeGui,RecolorLava, Reminders, ScreenshotActions,
			TimeChanger,

			// chat
			ChatFilter, CustomFilterRules, ChatCopy, ChatStacking, ContinuousChatLog, MoreChatHistory, ChatScroll
		).forEach { ModuleManager.register(it) }

		RequestUtils.sendUsageData()

		arrayOf(
			ConfigManager, GuiPrefs, InventoryPresets, MiningUtils
		).forEach { it.load() }
	}
}
