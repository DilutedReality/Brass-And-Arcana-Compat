package gg.compat.weather2fix.mixin.ships;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import gg.compat.weather2fix.ships.FarShips;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nothing pushes a paused far ship: no lift, no drag, no propellers (see FarShips). */
@Mixin(value = ServerSubLevel.class, remap = false)
abstract class ServerSubLevelMixin {
  @Inject(method = {"prePhysicsTick", "applyQueuedForces"}, at = @At("HEAD"), cancellable = true, remap = false)
  private void gg$noForces(SubLevelPhysicsSystem system, RigidBodyHandle handle, double timeStep, CallbackInfo ci) {
    if (FarShips.isPaused((ServerSubLevel) (Object) this)) ci.cancel();
  }
}
