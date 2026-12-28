package gg.compat.weather2fix.mixin.keys;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.platform.InputConstants;
import gg.compat.weather2fix.keys.HeldItemKeys;
import java.util.List;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * When the game hands a key press to every action on that key, leaves out the actions that lose to the item in the
 * player's hand (see HeldItemKeys). Releases always go to every action, so no key can get stuck down.
 */
@Mixin(KeyMapping.class)
public abstract class KeyDispatchMixin {
  @ModifyExpressionValue(method = "click", at = @At(value = "INVOKE", remap = false,
      target = "Lnet/neoforged/neoforge/client/settings/KeyMappingLookup;getAll(Lcom/mojang/blaze3d/platform/InputConstants$Key;)Ljava/util/List;"))
  private static List<KeyMapping> gg$click(List<KeyMapping> given, InputConstants.Key key) {
    return HeldItemKeys.receivers(given);
  }

  @ModifyExpressionValue(method = "set", at = @At(value = "INVOKE", remap = false,
      target = "Lnet/neoforged/neoforge/client/settings/KeyMappingLookup;getAll(Lcom/mojang/blaze3d/platform/InputConstants$Key;Z)Ljava/util/List;"))
  private static List<KeyMapping> gg$set(List<KeyMapping> given, InputConstants.Key key, boolean held) {
    return held ? HeldItemKeys.receivers(given) : given;
  }
}