package gg.compat.weather2fix.mixin.ships;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.ServerLevelPlot;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import gg.compat.weather2fix.ships.FarShips;
import java.util.List;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A paused far ship stays where it is, and its engines don't run (see FarShips). */
@Mixin(value = SubLevelPhysicsSystem.class, remap = false)
abstract class PhysicsSystemMixin {
  @Shadow @Final private PhysicsPipeline pipeline;

  @Inject(method = "updatePose", at = @At("HEAD"), cancellable = true, remap = false)
  private void gg$holdPaused(ServerSubLevel ship, CallbackInfo ci) {
    if (!FarShips.isPaused(ship)) return;
    FarShips.hold(this.pipeline, ship);
    ci.cancel();
  }

  @WrapOperation(method = "tick", remap = false, at = @At(value = "INVOKE", remap = false,
      target = "Ldev/ryanhcode/sable/sublevel/plot/ServerLevelPlot;getBlockEntityActors()Ljava/lang/Iterable;"))
  private Iterable<BlockEntitySubLevelActor> gg$noEngines(ServerLevelPlot plot, Operation<Iterable<BlockEntitySubLevelActor>> original) {
    return FarShips.isPaused(plot.getSubLevel()) ? List.of() : original.call(plot);
  }
}
