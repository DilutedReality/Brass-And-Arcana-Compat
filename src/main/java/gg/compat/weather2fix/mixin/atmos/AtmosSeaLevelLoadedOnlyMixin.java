package gg.compat.weather2fix.mixin.atmos;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import gg.compat.weather2fix.LoadedLand;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Every few seconds Create: Atmospherics looks for the height of the sea at up to 24 random spots within 128 blocks of every
 * player. It skips land that isn't loaded, but asks with hasChunk, which also says yes for land that is still being generated;
 * reading it then holds up the whole server. Here such land is skipped too.
 */
@Pseudo
@Mixin(targets = "com.enzonic.aeronauticswinds.ocean.waves.SeaLevel", remap = false)
public abstract class AtmosSeaLevelLoadedOnlyMixin {

  @WrapOperation(method = {"check", "wideWater"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;hasChunk(II)Z"))
  private static boolean gg$onlyReady(ServerLevel level, int chunkX, int chunkZ, Operation<Boolean> original) {
    return original.call(level, chunkX, chunkZ) && LoadedLand.ready(level, chunkX, chunkZ);
  }
}
