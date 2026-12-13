package xyz.vexo.events.impl

import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.state.BlockState
import xyz.vexo.events.Event

/**
 * Event fired after a single block changed in the client world (not for whole chunks, see [ChunkLoadEvent]).
 * Includes blocks broken by the player before the server has confirmed it.
 *
 * @param pos The position of the block
 * @param oldState The previous block state
 * @param newState The block state that is now in the world
 */
class BlockChangeEvent(val pos: BlockPos, val oldState: BlockState, val newState: BlockState) : Event()
