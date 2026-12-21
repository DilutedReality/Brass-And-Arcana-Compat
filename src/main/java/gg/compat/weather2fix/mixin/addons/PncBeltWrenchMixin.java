package gg.compat.weather2fix.mixin.addons;

import gg.compat.weather2fix.addons.AddonGuards;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Stops the crash when a PneumaticCraft wrench is used on a Create belt (see AddonGuards). With a Create version its
 * belt code does not fit, the click on a belt is passed on untouched: nothing happens instead of the game closing.
 */
@Pseudo
@Mixin(targets = "me.desht.pneumaticcraft.common.thirdparty.create.BeltWrenchBehaviour", remap = false)
public abstract class PncBeltWrenchMixin {
  @Inject(method = "apply", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
  private void gg$skipStaleBeltCall(UseOnContext context, BlockState state, CallbackInfoReturnable<InteractionResult> cir) {
    if (!AddonGuards.pncBeltWrenchUsable() && "create:belt".equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString())) {
      cir.setReturnValue(InteractionResult.PASS);
    }
  }
}
