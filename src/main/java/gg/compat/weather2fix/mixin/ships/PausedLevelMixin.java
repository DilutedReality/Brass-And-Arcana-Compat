package gg.compat.weather2fix.mixin.ships;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import gg.compat.weather2fix.ships.FarShips;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The blocks and entities of a paused far ship don't tick (see FarShips). Runs after Sable's own answer: they all tick. */
@Mixin(value = ServerLevel.class, priority = 1500)
abstract class PausedLevelMixin {
  @ModifyReturnValue(method = "shouldTickBlocksAt", at = @At("RETURN"))
  private boolean gg$pausedBlocks(boolean ticks, long chunk) {
    return ticks && !FarShips.isPausedPlot((ServerLevel) (Object) this, chunk);
  }

  @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
  private void gg$pausedEntities(Entity entity, CallbackInfo ci) {
    if (FarShips.isPausedEntity((ServerLevel) (Object) this, entity)) ci.cancel();
  }
}
