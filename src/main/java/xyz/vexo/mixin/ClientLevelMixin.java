package xyz.vexo.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.vexo.events.impl.BlockChangeEvent;

@Mixin(ClientLevel.class)
public class ClientLevelMixin {
    @Inject(method = "setBlocksDirty", at = @At("HEAD"))
    private void vexo$onBlockChange(BlockPos pos, BlockState oldState, BlockState newState, CallbackInfo ci) {
        new BlockChangeEvent(pos.immutable(), oldState, newState).postAndCatch();
    }
}
