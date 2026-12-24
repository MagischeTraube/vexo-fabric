package xyz.vexo.events

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.fabricmc.fabric.api.event.Event
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.fabricmc.fabric.api.event.player.UseItemCallback
import net.minecraft.network.protocol.common.ClientboundPingPacket
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket
import net.minecraft.resources.Identifier
import net.minecraft.resources.Identifier.fromNamespaceAndPath
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import xyz.vexo.Vexo
import xyz.vexo.events.impl.ActionBarEvent
import xyz.vexo.events.impl.ChatMessageCancelEvent
import xyz.vexo.events.impl.ChatMessageEvent
import xyz.vexo.events.impl.ChunkLoadEvent
import xyz.vexo.events.impl.ClientTickEvent
import xyz.vexo.events.impl.HudRenderEvent
import xyz.vexo.events.impl.ItemUseEvent
import xyz.vexo.events.impl.PacketReceiveEvent
import xyz.vexo.events.impl.ParticleReceiveEvent
import xyz.vexo.events.impl.RunEndEvent
import xyz.vexo.events.impl.ServerConnectEvent
import xyz.vexo.events.impl.ServerLeaveEvent
import xyz.vexo.events.impl.ServerTickEvent
import xyz.vexo.events.impl.TooltipEvent
import xyz.vexo.events.impl.WorldJoinEvent
import xyz.vexo.events.impl.WorldRenderEvent
import xyz.vexo.utils.IInitializable
import xyz.vexo.utils.SackUtils
import xyz.vexo.utils.removeFormatting

object EventDispatcher : IInitializable {
    private val HUD_LAYER: Identifier = fromNamespaceAndPath(Vexo.MOD_ID, "vexo_hud")
    private val EARLY_PHASE: Identifier = fromNamespaceAndPath(Vexo.MOD_ID, "vexo_early")
    private val LATE_PHASE: Identifier = fromNamespaceAndPath(Vexo.MOD_ID, "vexo_late")

    /** True if an [ItemUseEvent] was already posted in the current client tick. */
    private var usedItemThisTick = false

    var onServer = false
        private set

    override fun init() {
        EventBus.subscribe(this)

        ClientTickEvents.END_CLIENT_TICK.register { client ->
            usedItemThisTick = false
            ClientTickEvent.postAndCatch()
        }

        UseItemCallback.EVENT.register { player, level, hand ->
            postItemUse(player, level, hand)
            InteractionResult.PASS
        }

        UseBlockCallback.EVENT.register { player, level, hand, _ ->
            postItemUse(player, level, hand)
            InteractionResult.PASS
        }

        ClientChunkEvents.CHUNK_LOAD.register { _, chunk ->
            ChunkLoadEvent(chunk).postAndCatch()
        }

        HudElementRegistry.attachElementBefore(
            VanillaHudElements.SLEEP,
            HUD_LAYER
        ) { context, _ ->
            HudRenderEvent(context).postAndCatch()
        }

        ClientPlayConnectionEvents.JOIN.register { _, _, _ ->
            WorldJoinEvent.postAndCatch()
            if (!onServer) {
                onServer = true
                ServerConnectEvent.postAndCatch()
            }
        }

        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            onServer = false
            ServerLeaveEvent.postAndCatch()
        }

        LevelRenderEvents.COLLECT_SUBMITS.register { context ->
            WorldRenderEvent(context).postAndCatch()
        }

        ItemTooltipCallback.EVENT.register { stack, _, _, lines ->
            val screen = Vexo.mc.gui.screen() ?: return@register
            TooltipEvent(screen, stack, lines).postAndCatch()
        }

        ClientReceiveMessageEvents.ALLOW_GAME.addPhaseOrdering(EARLY_PHASE, Event.DEFAULT_PHASE)
        ClientReceiveMessageEvents.ALLOW_GAME.addPhaseOrdering(Event.DEFAULT_PHASE, LATE_PHASE)
        ClientReceiveMessageEvents.ALLOW_CHAT.addPhaseOrdering(EARLY_PHASE, Event.DEFAULT_PHASE)
        ClientReceiveMessageEvents.ALLOW_CHAT.addPhaseOrdering(Event.DEFAULT_PHASE, LATE_PHASE)

        ClientReceiveMessageEvents.ALLOW_GAME.register(EARLY_PHASE) { message, overlay ->
            val raw = message.string
            val clean = raw.removeFormatting()

            if (overlay) {
                ActionBarEvent(raw, clean).postAndCatch()
            } else {
                ChatMessageEvent(raw, clean).postAndCatch()
                SackUtils.parse(message)?.postAndCatch()
            }
            true
        }

        ClientReceiveMessageEvents.ALLOW_CHAT.register(EARLY_PHASE) { message, _, _, _, _ ->
            val raw = message.string
            ChatMessageEvent(raw, raw.removeFormatting()).postAndCatch()
            true
        }

        ClientReceiveMessageEvents.ALLOW_GAME.register(LATE_PHASE) { message, overlay ->
            if (overlay) return@register true

            val raw = message.string
            val cancelEvent = ChatMessageCancelEvent(raw, raw.removeFormatting(), message)
            cancelEvent.postAndCatch()
            !cancelEvent.isCancelled()
        }

        ClientReceiveMessageEvents.ALLOW_CHAT.register(LATE_PHASE) { message, _, _, _, _ ->
            val raw = message.string
            val cancelEvent = ChatMessageCancelEvent(raw, raw.removeFormatting(), message)
            cancelEvent.postAndCatch()
            !cancelEvent.isCancelled()
        }
    }

    private fun postItemUse(player: Player, level: Level, hand: InteractionHand) {
        if (!level.isClientSide || player !== Vexo.mc.player) return

        if (hand != InteractionHand.MAIN_HAND || usedItemThisTick) return

        val stack = player.getItemInHand(hand)
        if (stack.isEmpty) return

        usedItemThisTick = true
        ItemUseEvent(stack.copy()).postAndCatch()
    }

    @EventHandler
    fun onPacket(event: PacketReceiveEvent) {
        when (val packet = event.packet) {
            is ClientboundPingPacket -> {
                ServerTickEvent.postAndCatch()
            }

            is ClientboundLevelParticlesPacket -> {
                val particleEvent = ParticleReceiveEvent(packet)
                particleEvent.postAndCatch()
                if (particleEvent.isCancelled()) {
                    event.cancel()
                }
            }
        }
    }

    @EventHandler
    fun onChat(event: ChatMessageEvent) {
        if (event.unformattedMessage.contains("Score:") || event.unformattedMessage.contains("Tokens Earned:")) {
            RunEndEvent.postAndCatch()
        }
    }
}