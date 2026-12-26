package gg.compat.weather2fix.mixin.ships;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import gg.compat.weather2fix.ships.FarShips;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Scheduled block and fluid ticks of a paused far ship wait until it wakes up (see FarShips). */
@Mixin(value = ServerChunkCache.class, priority = 1500)
abstract class PausedChunkSourceMixin {
  @Shadow @Final ServerLevel level;

  @ModifyReturnValue(method = "isPositionTicking", at = @At("RETURN"))
  private boolean gg$pausedTicks(boolean ticks, long chunk) {
    return ticks && !FarShips.isPausedPlot(this.level, chunk);
  }

  /** Mobs asleep on the land under a far ship don't count towards the mob limit. */
  @ModifyArg(method = "tickChunks", index = 2, at = @At(value = "INVOKE",
      target = "Lnet/minecraft/world/level/NaturalSpawner;createState(ILjava/lang/Iterable;Lnet/minecraft/world/level/NaturalSpawner$ChunkGetter;Lnet/minecraft/world/level/LocalMobCapCalculator;)Lnet/minecraft/world/level/NaturalSpawner$SpawnState;"))
  private NaturalSpawner.ChunkGetter gg$sleepingMobs(NaturalSpawner.ChunkGetter chunks) {
    return (pos, consumer) -> {
      if (!FarShips.isAsleepLand(this.level, pos)) chunks.query(pos, consumer);
    };
  }
}
