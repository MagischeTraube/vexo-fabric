package xyz.vexo.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.vexo.events.impl.ChatMessageEvent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import xyz.vexo.features.impl.chat.ChatCopy;
import xyz.vexo.features.impl.chat.ChatScroll;
import xyz.vexo.features.impl.chat.ChatStacking;
import xyz.vexo.features.impl.chat.MoreChatHistory;
import xyz.vexo.utils.UtilsKt;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {

    @Unique
    private static boolean vexo$reentrant = false;

    @Shadow
    private int chatScrollbarPos;

    @Shadow
    private void addMessage(Component message, MessageSignature signature, GuiMessageSource source, GuiMessageTag tag) {
    }

    @Inject(
            method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void vexo$onAddMessage(Component message, MessageSignature signature, GuiMessageSource source, GuiMessageTag tag, CallbackInfo ci) {
        if (vexo$reentrant) return;

        if (source != GuiMessageSource.SYSTEM_CLIENT) {
            String formatted = message.getString();
            ChatMessageEvent event = new ChatMessageEvent(formatted, UtilsKt.removeFormatting(formatted));
            event.postAndCatch();
            if (event.isCancelled()) {
                ci.cancel();
                return;
            }
        }

        boolean handled = ChatStacking.handle((ChatComponent) (Object) this, message, display -> {
            vexo$reentrant = true;
            try {
                addMessage(display, signature, source, tag);
            } finally {
                vexo$reentrant = false;
            }
        });
        if (handled) ci.cancel();
    }

    @Inject(method = "addMessageToQueue", at = @At("HEAD"))
    private void vexo$recordTimestamp(GuiMessage message, CallbackInfo ci) {
        ChatCopy.recordTime(message, System.currentTimeMillis());
    }

    @ModifyExpressionValue(
            method = {"getHeight", "addMessageToDisplayQueue"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;isChatFocused()Z")
    )
    private boolean vexo$focusedWhilePeeking(boolean original) {
        return original || ChatScroll.isPeeking();
    }

    // vanilla clamps before the new line is added, which shifts the view when scrolled to the top
    @WrapOperation(
            method = "addMessageToDisplayQueue",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;scrollChat(I)V")
    )
    private void vexo$keepScrollPosition(ChatComponent chat, int amount, Operation<Void> original) {
        if (ChatScroll.shouldLockPosition()) chatScrollbarPos += amount;
        else original.call(chat, amount);
    }

    @ModifyExpressionValue(method = {"addMessageToQueue", "addMessageToDisplayQueue"},
            at = @At(value = "CONSTANT", args = "intValue=100"))
    private int vexo$historyLimit(int original) {
        return MoreChatHistory.limit();
    }
}
