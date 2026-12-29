package xyz.vexo.features.impl.mining

import java.awt.Color
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import xyz.vexo.Vexo.mc
import xyz.vexo.config.impl.BooleanSetting
import xyz.vexo.config.impl.ColorSetting
import xyz.vexo.config.impl.SelectorOption
import xyz.vexo.config.impl.SelectorSetting
import xyz.vexo.config.impl.SliderSetting
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.BlockChangeEvent
import xyz.vexo.events.impl.ClientTickEvent
import xyz.vexo.events.impl.WorldJoinEvent
import xyz.vexo.events.impl.WorldRenderEvent
import xyz.vexo.features.Module
import xyz.vexo.utils.CommissionUtils
import xyz.vexo.utils.Location
import xyz.vexo.utils.LocationUtils
import xyz.vexo.utils.drawBoxOutline
import xyz.vexo.utils.drawFilledBox

object TitaniumHighlight : Module(
    name = "Titanium Highlight",
    description = "Highlights visible Titanium around you while you have a Titanium commission"
) {
    private enum class Style(override val displayName: String, val hasOutline: Boolean, val hasFill: Boolean) : SelectorOption {
        OUTLINE("Outline", hasOutline = true, hasFill = false),
        FILLED("Filled", hasOutline = false, hasFill = true),
        BOTH("Filled + Outline", hasOutline = true, hasFill = true)
    }

    private const val SCAN_INTERVAL_TICKS = 10
    private const val AREA_COMMISSION_SUFFIX = " Titanium"
    private val TITANIUM_BLOCK = Blocks.POLISHED_DIORITE

    private val color by ColorSetting(
        name = "Color",
        default = Color(255, 255, 255, 255)
    )
    private val style by SelectorSetting(
        name = "Style",
        description = "How the Titanium is highlighted",
        default = Style.OUTLINE
    )
    private val fillOpacity by SliderSetting(
        name = "Fill Opacity (%)",
        description = "How solid the fill is",
        default = 40.0,
        min = 5.0,
        max = 100.0,
        increment = 5.0
    ).dependsOn { style.hasFill }
    private val range by SliderSetting(
        name = "Range",
        description = "How many blocks around you are searched",
        default = 12.0,
        min = 4.0,
        max = 20.0,
        increment = 1.0
    )
    private val onlyForCommission by BooleanSetting(
        name = "Only For Commissions",
        description = "Only highlight Titanium that counts for one of your commissions. Off = always in the Dwarven Mines",
        default = true
    )

    private val titanium = mutableSetOf<BlockPos>()
    private var tick = 0

    override fun onDisable() {
        super.onDisable()
        titanium.clear()
    }

    @EventHandler
    fun onTick(event: ClientTickEvent) {
        if (++tick % SCAN_INTERVAL_TICKS != 0) return
        titanium.clear()
        if (shouldHighlight()) scan()
    }

    @EventHandler
    fun onBlockChange(event: BlockChangeEvent) {
        if (event.newState.block != TITANIUM_BLOCK) titanium.remove(event.pos)
    }

    @EventHandler
    fun onWorldJoin(event: WorldJoinEvent) = titanium.clear()

    @EventHandler
    fun onWorldRender(event: WorldRenderEvent) {
        val fillAlpha = (fillOpacity / 100 * 255).toInt()
        titanium.map(::AABB).forEach { box ->
            if (style.hasFill) event.context.drawFilledBox(box, color, fillAlpha)
            if (style.hasOutline) event.context.drawBoxOutline(box, color, color.alpha)
        }
    }

    private fun shouldHighlight(): Boolean {
        val player = mc.player ?: return false
        if (!LocationUtils.isIn(Location.DwarvenMines) || CommissionUtils.isInGlaciteArea(player.z)) return false
        return !onlyForCommission ||
            CommissionUtils.commissions.any { !it.isDone && "Titanium" in it.name && countsHere(it.name) }
    }

    /** "Upper Mines Titanium" only counts in the Upper Mines, "Titanium Miner" everywhere. */
    private fun countsHere(commissionName: String): Boolean {
        if (!commissionName.endsWith(AREA_COMMISSION_SUFFIX)) return true
        val area = CommissionUtils.currentArea ?: return true
        return commissionName.removeSuffix(AREA_COMMISSION_SUFFIX) in area
    }

    private fun scan() {
        val level = mc.level ?: return
        val center = mc.player?.blockPosition() ?: return
        val radius = range.toInt()
        BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))
            .forEach { cursor ->
                if (level.getBlockState(cursor).block == TITANIUM_BLOCK) titanium += cursor.immutable()
            }
    }
}
