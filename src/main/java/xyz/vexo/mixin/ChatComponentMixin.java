package xyz.vexo.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.vexo.features.impl.chat.ChatCopy;
import xyz.vexo.features.impl.chat.ChatScroll;
import xyz.vexo.features.impl.chat.ChatStacking;
import xyz.vexo.features.impl.chat.MoreChatHistory;

@Mixin(value = ChatComponent.class, priority = Integer.MAX_VALUE)
public abstract class ChatComponentMixin {

    @Shadow
    private int chatScrollbarPos;

    @ModifyVariable(
            method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
            at = @At("HEAD"),
            argsOnly = true
    )
    private Component vexo$stackMessage(Component message) {
        return ChatStacking.compact((ChatComponent) (Object) this, message);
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

    @WrapOperation(
            method = "addMessageToDisplayQueue",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;scrollChat(I)V")
    )
    private void vexo$keepScrollPosition(ChatComponent chat, int amount, Operation<Void> original) {
        if (ChatScroll.shouldLockPosition()) chatScrollbarPos += amount;
        else original.call(chat, amount);
    }

    @ModifyExpressionValue(
            method = {"addMessageToQueue", "addMessageToDisplayQueue"},
            at = @At(value = "CONSTANT", args = "intValue=100")
    )
    private int vexo$historyLimit(int original) {
        return MoreChatHistory.limit();
    }
}