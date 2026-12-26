package gg.compat.weather2fix.mixin.atmos;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import gg.compat.weather2fix.LoadedLand;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** The same as AtmosSeaLevelLoadedOnlyMixin for the search for heaters around a possible greenhouse. */
@Pseudo
@Mixin(targets = "com.enzonic.aeronauticswinds.season.GreenhouseDetector", remap = false)
public abstract class AtmosGreenhouseLoadedOnlyMixin {

  @WrapOperation(method = "detectGreenhouse", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;hasChunk(II)Z"))
  private static boolean gg$onlyReady(Level level, int chunkX, int chunkZ, Operation<Boolean> original) {
    return original.call(level, chunkX, chunkZ) && LoadedLand.ready(level, chunkX, chunkZ);
  }
}
