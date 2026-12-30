package xyz.vexo.hud

import net.minecraft.client.gui.GuiGraphicsExtractor
import xyz.vexo.config.impl.HudSetting
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.HudRenderEvent
import xyz.vexo.features.Module
import xyz.vexo.features.ModuleManager
import xyz.vexo.Vexo.mc
import xyz.vexo.events.EventBus
import xyz.vexo.utils.renderString


/**
 * Manager for handling all HUD elements in the client.
 * Automatically renders all active HUDs that meet their visibility conditions.
 */
object HudManager {
    private val registeredHuds = mutableListOf<HudSetting>()
    private val moduleByHud: Map<HudSetting, Module> by lazy {
        buildMap {
            ModuleManager.getAllModules().forEach { module ->
                module.settings.filterIsInstance<HudSetting>().forEach { put(it, module) }
            }
        }
    }

    init {
        EventBus.subscribe(this)
    }

    /**
     * Registers a HUD setting to be managed by this manager.
     * Called automatically when a HudSetting is created.
     */
    fun registerHud(hudSetting: HudSetting) {
        if (hudSetting !in registeredHuds) {
            registeredHuds.add(hudSetting)
        }
    }

    /**
     * Event handler that renders all active HUDs.
     * This is automatically called via the EventBus when RenderEvent is posted.
     */
    @EventHandler
    fun onRender(event: HudRenderEvent) {
        if (mc.gui.screen() is MoveActiveHudsGui) return
        renderHuds(event.context)
    }

    /**
     * Renders all visible HUDs.
     *
     * @param context The drawing context
     */
    private fun renderHuds(context: GuiGraphicsExtractor) {
        registeredHuds.forEach { hudSetting ->
            val module = moduleByHud[hudSetting]
            if (module?.enabled == true && hudSetting.shouldRender()) {
                val hudElement = hudSetting.getCurrentValue()
                if (hudElement.text.isNotEmpty()) {
                    renderHud(context, hudElement)
                }
            }
        }
    }

    /**
     * Renders a single HUD element with proper scaling.
     *
     * @param context The drawing context
     * @param hud The HUD element to render
     */
    private fun renderHud(context: GuiGraphicsExtractor, hud: HudElement) {
        renderString(context, hud.text, hud.x.toFloat(), hud.y.toFloat(), hud.scale)
    }

    /**
     * Gets all HUDs that should be shown in the MoveActiveHudsGui.
     * Returns HUDs where the module is enabled and dependsOn conditions are met.
     */
    fun getActiveHuds(): List<HudSetting> {
        return registeredHuds.filter { hudSetting ->
            val module = moduleByHud[hudSetting]
            module?.enabled == true && hudSetting.shouldShowInGui()
        }
    }

    fun moduleOf(hudSetting: HudSetting): Module? = moduleByHud[hudSetting]

    /** The feature a HUD belongs to, followed by the HUD's own name if the feature has several. */
    fun displayName(hudSetting: HudSetting): String {
        val module = moduleByHud[hudSetting] ?: return hudSetting.name
        val hasSeveralHuds = module.settings.count { it is HudSetting } > 1
        return if (hasSeveralHuds) "${module.name}: ${hudSetting.name.removePrefix("Move ")}" else module.name
    }

    /**
     * Gets all registered HUDs
     */
    fun getAllHuds(): List<HudSetting> = registeredHuds.toList()

}