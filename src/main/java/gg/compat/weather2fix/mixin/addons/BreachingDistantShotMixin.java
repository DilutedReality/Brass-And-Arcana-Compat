package gg.compat.weather2fix.mixin.addons;

import gg.compat.weather2fix.addons.AddonGuards;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Stops the crash of TaCZ Tactical Breaching on the first far-away shot (see AddonGuards). Its playTaczSound
 * answers "true" when it played the sound of the gun and "false" when it has none; on "false" the add-on plays its
 * own generic far-shot sound. With a TaCZ it was not written for, this answers "false" before the broken call.
 */
@Pseudo
@Mixin(targets = "com.victoriomods.taczballisticbreaching.ClientDistantGunshotHandler", remap = false)
public abstract class BreachingDistantShotMixin {
  @Inject(method = "playTaczSound", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
  private static void gg$skipStaleGunSound(CallbackInfoReturnable<Boolean> cir) {
    if (!AddonGuards.breachingGunSoundUsable()) cir.setReturnValue(false);
  }
}
