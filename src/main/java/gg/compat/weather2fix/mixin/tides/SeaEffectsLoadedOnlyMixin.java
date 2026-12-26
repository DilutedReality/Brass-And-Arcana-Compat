package gg.compat.weather2fix.mixin.tides;

import gg.compat.weather2fix.LoadedLand;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Sable Waves looks for the water surface at random spots around every player (spray on wave crests, surf). Each look loads
 * the chunk there, and generates it if it doesn't exist yet. After a teleport to new land the whole server stood still for
 * 30 to 55 seconds. Here a chunk that isn't loaded has no water: no spray there, and nothing is loaded or generated for it.
 */
@Pseudo
@Mixin(targets = {"dev.ashok.sablewaves.visual.CrestParticles", "dev.ashok.sablewaves.visual.OceanEffects"}, remap = false)
public abstract class SeaEffectsLoadedOnlyMixin {

  @WrapOperation(method = {"findWaterSurface", "waterDepth"}, at = @At(value = "INVOKE",
      target = "Lnet/minecraft/server/level/ServerLevel;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;"))
  private static FluidState gg$onlyLoaded(ServerLevel level, BlockPos pos, Operation<FluidState> original) {
    if (!LoadedLand.ready(level, pos)) return Fluids.EMPTY.defaultFluidState();
    return original.call(level, pos);
  }
}
