package gg.compat.weather2fix.mixin.atmos;

import gg.compat.weather2fix.AtmosCameraWave;
import net.minecraft.client.Camera;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A camera above Create: Atmospherics' wave surface is not under water, even inside sea-level water blocks (see AtmosCameraWave). */
@Mixin(value = Camera.class, remap = false)
public abstract class AtmosCameraWaveFogMixin {
  @Inject(method = "getFluidInCamera", at = @At("RETURN"), cancellable = true, remap = false)
  private void gg$aboveTheWave(CallbackInfoReturnable<FogType> cir) {
    if (cir.getReturnValue() == FogType.WATER && AtmosCameraWave.aboveWave((Camera) (Object) this)) cir.setReturnValue(FogType.NONE);
  }
}
