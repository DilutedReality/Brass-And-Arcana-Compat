package gg.compat.weather2fix.mixin.addons;

import gg.compat.weather2fix.addons.AddonGuards;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Stops the crash of the Ars Elemental Rainbow Prism Lens (see AddonGuards). The lens converts a spell projectile
 * that is not rainbow coloured yet; when Ars Nouveau lacks the method the lens asks, this gives the same answer from
 * the particle colour of the projectile.
 */
@Pseudo
@Mixin(targets = "alexthw.ars_elemental.common.blocks.prism.RainbowPrismLens", remap = false)
public abstract class ArsRainbowLensMixin {
  @Inject(method = "canConvert", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
  private void gg$answerWithoutMissingMethod(@Coerce Entity spell, Level level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
    if (!AddonGuards.arsRainbowUsable()) cir.setReturnValue(!AddonGuards.isRainbowSpell(spell));
  }
}
