package gg.compat.weather2fix.mixin.atmos;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import gg.compat.weather2fix.LoadedLand;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Create: Atmospherics changes snow, ice, puddles, plants and beaches at random spots around every player, and storms lift
 * loose blocks there. It reads the land first, ready or not. It already skips spots that another player covers; here it also
 * skips land that isn't ready.
 */
@Pseudo
@Mixin(targets = {"com.enzonic.aeronauticswinds.weather.WeatherBlockEffects", "com.enzonic.aeronauticswinds.season.SeasonalWorldEffects",
    "com.enzonic.aeronauticswinds.ocean.shore.BeachFormation"}, remap = false)
public abstract class AtmosPlayerAreaLoadedOnlyMixin {

  @WrapOperation(method = {"processPlayerArea", "processPlayerSurroundings", "damageExposedVegetation", "look"}, at = @At(value = "INVOKE",
      target = "Lcom/enzonic/aeronauticswinds/util/PlayerAreas;coveredBy(Ljava/util/List;III)Z"))
  private static boolean gg$onlyReady(List<? extends Entity> others, int x, int z, int radius, Operation<Boolean> original, @Local(argsOnly = true) ServerLevel level) {
    return !LoadedLand.ready(level, x >> 4, z >> 4) || original.call(others, x, z, radius);
  }

  @WrapOperation(method = "liftLooseBlocks", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;hasChunkAt(Lnet/minecraft/core/BlockPos;)Z"))
  private static boolean gg$onlyReady(ServerLevel level, BlockPos pos, Operation<Boolean> original) {
    return original.call(level, pos) && LoadedLand.ready(level, pos);
  }
}
