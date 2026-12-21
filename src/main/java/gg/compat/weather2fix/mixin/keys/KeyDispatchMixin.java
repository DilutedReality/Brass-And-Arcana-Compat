package gg.compat.weather2fix.mixin.keys;

import com.mojang.blaze3d.platform.InputConstants;
import gg.compat.weather2fix.keys.HeldItemKeys;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * After the game has given a key press to every action bound to that key, takes it back from the actions that lose
 * to the item in the player's hand (see HeldItemKeys). Releases are never touched, so no key can get stuck down.
 */
@Mixin(KeyMapping.class)
public abstract class KeyDispatchMixin {
  @Inject(method = "click", at = @At("TAIL"))
  private static void gg$afterClick(InputConstants.Key key, CallbackInfo ci) {
    HeldItemKeys.afterPress(key, true);
  }

  @Inject(method = "set", at = @At("TAIL"))
  private static void gg$afterSet(InputConstants.Key key, boolean held, CallbackInfo ci) {
    if (held) HeldItemKeys.afterPress(key, false);
  }
}
