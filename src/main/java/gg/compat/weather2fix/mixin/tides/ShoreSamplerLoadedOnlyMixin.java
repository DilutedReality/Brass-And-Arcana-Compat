package gg.compat.weather2fix.mixin.tides;

import gg.compat.weather2fix.LoadedLand;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** The same as SeaEffectsLoadedOnlyMixin for Sable Waves' search for the nearest shore: land that isn't loaded is no water. */
@Pseudo
@Mixin(targets = "dev.ashok.sablewaves.ocean.ShoreSampler", remap = false)
public abstract class ShoreSamplerLoadedOnlyMixin {

  @WrapOperation(method = "isWater", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/world/level/Level;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;"))
  private static FluidState gg$onlyLoaded(Level level, BlockPos pos, Operation<FluidState> original) {
    if (!LoadedLand.ready(level, pos)) return Fluids.EMPTY.defaultFluidState();
    return original.call(level, pos);
  }
}
