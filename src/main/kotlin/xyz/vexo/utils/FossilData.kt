package xyz.vexo.utils

import net.minecraft.core.BlockPos
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.levelgen.structure.BoundingBox
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.Shapes
import net.minecraft.world.phys.shapes.VoxelShape
import xyz.vexo.Vexo.mc
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.BlockChangeEvent
import xyz.vexo.events.impl.ChunkLoadEvent
import xyz.vexo.events.impl.MineshaftDetectedEvent
import xyz.vexo.events.impl.ServerLeaveEvent
import xyz.vexo.events.impl.WorldJoinEvent

class Fossil(val blocks: Set<BlockPos>) {
    /** Center of the whole fossil (bounding box). */
    val center: Vec3 = AABB.of(BoundingBox.encapsulatingPositions(blocks).orElseThrow()).center
}

object FossilData {

    var active: Fossil? = null
        private set

    private val presentBlocks = HashMap<BlockPos, VoxelShape>()

    var outline: VoxelShape = Shapes.empty()
        private set

    val presentCount: Int get() = presentBlocks.size
    val totalCount: Int get() = active?.blocks?.size ?: 0

    @EventHandler
    fun onWorldJoin(event: WorldJoinEvent) = clear()

    @EventHandler
    fun onLeave(event: ServerLeaveEvent) = clear()

    @EventHandler
    fun onMineshaft(event: MineshaftDetectedEvent) = load(event.type)

    @EventHandler
    fun onChunkLoad(event: ChunkLoadEvent) {
        val fossil = active ?: return
        update(fossil.blocks.filter { ChunkPos.containing(it) == event.chunk.pos })
    }

    @EventHandler
    fun onBlockChange(event: BlockChangeEvent) {
        if (active?.blocks?.contains(event.pos) == true) update(listOf(event.pos))
    }

    private fun clear() {
        active = null
        presentBlocks.clear()
        outline = Shapes.empty()
    }

    private fun load(type: MineshaftType?) {
        clear()
        active = type?.let { fossils[it] }?.also { update(it.blocks) }
    }

    private fun update(positions: Collection<BlockPos>) {
        val level = mc.level ?: return
        if (positions.isEmpty()) return

        for (pos in positions) {
            val shape = if (level.isLoaded(pos)) level.getBlockState(pos).getShape(level, pos) else Shapes.block()
            if (shape.isEmpty) presentBlocks.remove(pos) else presentBlocks[pos] = shape
        }
        outline = mergeBlockShapes(presentBlocks)
    }

    private fun fossil(build: MutableSet<BlockPos>.() -> Unit) = Fossil(buildSet(build))

    private fun MutableSet<BlockPos>.block(x: Int, y: Int, z: Int) {
        add(BlockPos(x, y, z))
    }

    /** Vertical line of blocks, [ys] inclusive. */
    private fun MutableSet<BlockPos>.column(x: Int, ys: IntRange, z: Int) = ys.forEach { block(x, it, z) }

    private val fossils: Map<MineshaftType, Fossil> = mapOf(
        MineshaftType.TOPA_1 to fossil {
            block(-160, 3, -194)
            block(-160, 7, -194)
            block(-160, 4, -195)
            block(-160, 7, -195)
            column(-160, 4..7, -196)

            block(-161, 3, -191)
            block(-161, 8, -191)
            block(-161, 4, -190)
            column(-161, 7..8, -190)
            column(-161, 4..7, -189)

            block(-164, 3, -195)
            block(-164, 8, -195)
            block(-164, 4, -196)
            column(-164, 7..8, -196)
            column(-164, 4..7, -197)

            block(-165, 3, -192)
            block(-165, 8, -192)
            block(-165, 4, -191)
            column(-165, 7..8, -191)
            column(-165, 4..7, -190)

            block(-168, 3, -196)
            block(-168, 8, -196)
            column(-168, 4..5, -197)
            column(-168, 7..8, -197)
            column(-168, 4..7, -198)
            block(-168, 8, -195)
            block(-168, 7, -194)

            column(-169, 3..4, -191)
        },

        MineshaftType.AQUA_2 to fossil {
            block(-125, 29, -185)
            column(-125, 32..33, -185)
            block(-124, 33, -185)
            column(-126, 29..32, -185)

            column(-124, 29..30, -183)

            block(-122, 28, -180)

            block(-117, 28, -182)

            block(-120, 27, -184)
            block(-120, 31, -184)
            block(-119, 28, -184)
            block(-119, 31, -184)
            column(-118, 28..31, -184)

            block(-119, 29, -189)
            column(-119, 31..32, -189)
            column(-118, 29..31, -189)
            block(-120, 32, -189)
            block(-121, 32, -189)

            block(-122, 28, -190)
            block(-123, 29, -190)
            block(-123, 32, -190)
            column(-124, 29..30, -190)
            column(-124, 32..33, -190)
            column(-125, 30..32, -190)
        },

        MineshaftType.JADE_1 to fossil {
            block(-114, 18, -178)
            block(-114, 21, -178)
            column(-115, 18..22, -179)

            block(-111, 18, -176)
            column(-111, 21..22, -176)
            column(-110, 18..21, -175)
            block(-112, 22, -177)

            block(-109, 18, -180)
            column(-109, 22..23, -180)
            column(-108, 18..22, -179)
            block(-110, 23, -181)

            block(-112, 18, -182)
            block(-112, 22, -182)
            column(-113, 18..22, -183)

            block(-107, 18, -184)
            column(-107, 21..22, -184)
            column(-106, 18..21, -183)
            block(-108, 22, -185)

            block(-111, 18, -186)
            column(-111, 22..23, -186)
            column(-112, 18..22, -187)
            block(-110, 23, -185)
        },

        MineshaftType.CITR_2 to fossil {
            column(-183, 4..6, -174)
            block(-182, 5, -174)

            block(-182, 4, -172)
            block(-182, 6, -172)
            column(-181, 4..6, -172)
            block(-183, 7, -172)

            block(-181, 4, -169)
            column(-181, 7..8, -169)
            column(-180, 4..7, -169)
            block(-182, 8, -169)

            block(-184, 3, -167)
            block(-183, 3, -167)
            block(-183, 7, -167)
            block(-182, 4, -167)
            block(-182, 7, -167)
            column(-181, 4..7, -167)

            block(-185, 3, -165)
            block(-185, 7, -165)
            column(-184, 3..4, -165)
            column(-184, 6..7, -165)
            column(-183, 4..6, -165)
        },

        MineshaftType.TUNG_1 to fossil {
            column(-175, 11..13, -171)

            column(-176, 13..14, -172)

            column(-177, 11..14, -169)
            column(-178, 13..15, -170)
            block(-179, 15, -171)
        },

        MineshaftType.PERI_1 to fossil {
            block(-131, 21, -180)
            column(-131, 24..25, -180)
            column(-132, 21..24, -179)
            block(-130, 26, -181)

            column(-133, 21..22, -182)
            column(-133, 25..26, -182)
            column(-134, 22..25, -181)
            column(-132, 26..27, -183)

            column(-134, 21..22, -184)
            column(-135, 22..24, -184)
            column(-135, 24..25, -185)
            column(-134, 25..26, -185)
            column(-133, 26..27, -186)
        },

        MineshaftType.JASP_1 to fossil {
            column(-111, 8..10, -188)
            column(-110, 10..11, -188)
            block(-110, 12, -186)

            block(-110, 8, -186)

            column(-110, 9..11, -186)

            column(-109, 12..13, -186)
            block(-108, 13, -186)

            column(-109, 8..12, -184)
            column(-108, 12..14, -184)
            block(-107, 14, -184)
        },

        MineshaftType.PERI_2 to fossil {
            for (x in listOf(-119, -116, -113)) {
                column(x, 22..23, -168)
                column(x, 23..25, -169)
                column(x, 25..26, -168)

                column(x, 22..23, -162)
                column(x, 23..25, -161)
                column(x, 25..26, -162)

                block(x, 25, -163)
                block(x, 25, -164)
            }
        }
    )
}