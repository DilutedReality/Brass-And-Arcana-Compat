package gg.compat.weather2fix.mixin.server;

import gg.compat.weather2fix.StopGuard;
import net.minecraft.server.level.ChunkHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** See StopGuard: after 20 seconds of stopping, a chunk still busy with world generation is saved as it is. */
@Mixin(ChunkHolder.class)
public abstract class ChunkHolderStopMixin {
  @Inject(method = "isReadyForSaving", at = @At("RETURN"), cancellable = true)
  private void gg$saveAsIsWhenStopping(CallbackInfoReturnable<Boolean> cir) {
    if (!cir.getReturnValueZ() && StopGuard.saveAsIs()) cir.setReturnValue(true);
  }
}
