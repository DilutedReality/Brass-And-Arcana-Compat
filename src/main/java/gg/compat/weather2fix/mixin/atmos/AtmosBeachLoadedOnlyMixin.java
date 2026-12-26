package gg.compat.weather2fix.mixin.atmos;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import gg.compat.weather2fix.LoadedLand;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Create: Atmospherics remembers for a minute how high the beach is at a spot, and doesn't remember land that isn't loaded.
 * Land that is still being generated has to count as not loaded here too, or it would remember "no beach" for that minute.
 */
@Pseudo
@Mixin(targets = "com.enzonic.aeronauticswinds.ocean.contact.Swash", remap = false)
public abstract class AtmosBeachLoadedOnlyMixin {

  @WrapOperation(method = "tagged", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;hasChunkAt(Lnet/minecraft/core/BlockPos;)Z"))
  private static boolean gg$onlyReady(Level level, BlockPos pos, Operation<Boolean> original) {
    return original.call(level, pos) && LoadedLand.ready(level, pos);
  }
}
