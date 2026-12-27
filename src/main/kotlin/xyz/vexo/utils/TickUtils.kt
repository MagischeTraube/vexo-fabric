package xyz.vexo.utils

import xyz.vexo.Vexo.mc
import xyz.vexo.events.impl.ClientTickEvent
import xyz.vexo.events.impl.ServerTickEvent
import xyz.vexo.events.EventBus
import xyz.vexo.events.EventHandler

/**
 * Runs actions on the client thread after a number of client or server ticks.
 * Actions can be scheduled from any thread, also from inside another scheduled action.
 */
object TickScheduler {

    private val clientQueue = TickQueue()
    private val serverQueue = TickQueue()

    init {
        EventBus.subscribe(this)
    }

    @EventHandler
    fun onClientTick(event: ClientTickEvent) {
        clientQueue.tick()
    }

    // Server ticks arrive on the network thread
    @EventHandler
    fun onServerTick(event: ServerTickEvent) {
        mc.execute(serverQueue::tick)
    }

    fun scheduleClient(ticks: Int, action: () -> Unit) = clientQueue.schedule(ticks, action)

    fun scheduleServer(ticks: Int, action: () -> Unit) = serverQueue.schedule(ticks, action)
}

private class TickQueue {

    private class ScheduledTask(val dueTick: Long, val action: () -> Unit)

    private var currentTick = 0L
    private var tasks = listOf<ScheduledTask>()

    @Synchronized
    fun schedule(ticks: Int, action: () -> Unit) {
        tasks += ScheduledTask(currentTick + ticks.coerceAtLeast(1), action)
    }

    fun tick() {
        takeDueTasks().forEach { task ->
            runCatching(task.action).onFailure { logError(it, this) }
        }
    }

    @Synchronized
    private fun takeDueTasks(): List<ScheduledTask> {
        currentTick++
        val (due, waiting) = tasks.partition { it.dueTick <= currentTick }
        tasks = waiting
        return due
    }
}

/**
 * Schedules an action to be executed after a specified number of client ticks.
 *
 * @param ticks The number of ticks to wait before executing the action. Values <= 0 will be treated as 1.
 * @param action The action to be executed.
 */
fun runAfterClientTicks(ticks: Int, action: () -> Unit) {
    TickScheduler.scheduleClient(ticks, action)
}

/**
 * Schedules an action to be executed after a specified number of server ticks.
 *
 * @param ticks The number of ticks to wait before executing the action. Values <= 0 will be treated as 1.
 * @param action The action to be executed.
 */
fun runAfterServerTicks(ticks: Int, action: () -> Unit) {
    TickScheduler.scheduleServer(ticks, action)
}
