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

/**
 * Sable Waves measures how far open water runs upwind of every ship ("fetch", up to maxFetchBlocks, 320 by default)
 * by reading the water every few blocks on the physics thread. Each read loads its chunk, and generates it if it
 * doesn't exist yet. In a new world, a ship near ungenerated land made the server generate chunks in the middle of a
 * tick and stop for a minute (watchdog). Here a chunk that isn't loaded counts as land: the fetch ends at the edge of
 * the loaded world, and nothing is ever loaded or generated for it.
 */
@Pseudo
@Mixin(targets = "dev.ashok.sablewaves.ocean.FetchSampler", remap = false)
public abstract class FetchSamplerLoadedOnlyMixin {

  @WrapOperation(method = "sample", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/world/level/Level;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;"))
  private static FluidState gg$onlyLoaded(Level level, BlockPos pos, Operation<FluidState> original) {
    if (!LoadedLand.ready(level, pos)) return Fluids.EMPTY.defaultFluidState();
    return original.call(level, pos);
  }
}
