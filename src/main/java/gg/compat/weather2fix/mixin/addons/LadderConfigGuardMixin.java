package gg.compat.weather2fix.mixin.addons;

import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * NeoForge's ladder check (LivingEntity.onClimbable) reads a server setting, "full bounding box ladders". While a
 * world is being left, the server settings are already unloaded but the client still draws frames, and a mod that asks
 * a player whether they are climbing during those frames (lr-tactical's idle animations do, every frame, for every
 * player) gets "Cannot get config value before config is loaded". Use the setting's default (off) in that moment.
 */
@Mixin(value = CommonHooks.class, remap = false)
public abstract class LadderConfigGuardMixin {
  @Redirect(method = "isLivingOnLadder", remap = false, require = 0,
      at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/common/ModConfigSpec$BooleanValue;get()Ljava/lang/Object;", remap = false))
  private static Object gg$ladderSettingWhileUnloaded(ModConfigSpec.BooleanValue value) {
    try {
      return value.get();
    } catch (IllegalStateException notLoaded) {
      return Boolean.FALSE;
    }
  }
}
