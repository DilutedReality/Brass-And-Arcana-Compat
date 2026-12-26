package gg.compat.weather2fix.mixin.atmos;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import gg.compat.weather2fix.LoadedLand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Create: Atmospherics' height of the land without leaves (falling leaves around players, wind near the ground) reads land
 * that isn't ready on a server. Its own answer for missing land in the player's game is the lowest height, and everything
 * that asks skips that; here a server gives the same answer instead of waiting.
 */
@Pseudo
@Mixin(targets = "com.enzonic.aeronauticswinds.util.Surface", remap = false)
public abstract class AtmosSurfaceLoadedOnlyMixin {

  @WrapOperation(method = "noLeaves", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getHeight(Lnet/minecraft/world/level/levelgen/Heightmap$Types;II)I"))
  private static int gg$onlyReady(Level level, Heightmap.Types type, int x, int z, Operation<Integer> original) {
    return LoadedLand.ready(level, x >> 4, z >> 4) ? original.call(level, type, x, z) : level.getMinBuildHeight();
  }
}
