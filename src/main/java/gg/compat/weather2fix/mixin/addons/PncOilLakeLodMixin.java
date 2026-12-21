package gg.compat.weather2fix.mixin.addons;

import net.minecraft.world.level.WorldGenLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * PneumaticCraft asks for the dimension of every possible oil lake position through level.getLevel(). Turbo for
 * Distant Horizons plans the lakes of distant terrain on a stand-in level with no real level behind it; there that
 * call throws, nothing catches it and the whole distant terrain tile is lost ("Failed to generate LOD tile", about
 * 50 tiles in one evening of Circuits & Sigils). On a level that cannot name its dimension the question is skipped:
 * PneumaticCraft only adds oil lakes to overworld biomes, so the answer there is yes.
 */
@Pseudo
@Mixin(targets = "me.desht.pneumaticcraft.common.worldgen.OilLakeFilter$DimensionFilter", remap = false)
public abstract class PncOilLakeLodMixin {
  @Inject(method = "isDimensionOK", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
  private static void gg$standInLevel(WorldGenLevel level, CallbackInfoReturnable<Boolean> cir) {
    try {
      level.getLevel();
    } catch (UnsupportedOperationException noRealLevel) {
      cir.setReturnValue(true);
    }
  }
}
