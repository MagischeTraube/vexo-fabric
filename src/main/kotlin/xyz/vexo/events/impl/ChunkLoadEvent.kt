package xyz.vexo.events.impl

import net.minecraft.world.level.chunk.LevelChunk
import xyz.vexo.events.Event

/**
 * Event fired after a chunk was loaded into the client world.
 *
 * @param chunk The loaded chunk
 */
class ChunkLoadEvent(val chunk: LevelChunk) : Event()
