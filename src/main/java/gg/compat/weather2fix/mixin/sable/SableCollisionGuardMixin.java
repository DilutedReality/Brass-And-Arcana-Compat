package gg.compat.weather2fix.mixin.sable;

import gg.compat.weather2fix.SableCollisionGuard;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Server crash "Cannot read field horizontalCollision because this.sable$collisionInfo is null" when a mob moved
 * through an Immersive Portals portal: Sable records each entity's collision result while the game runs collide(),
 * but in a portal's mouth Immersive Portals does that collision itself, so Sable's record is never made. Sable then
 * reads the missing record a few lines later. Just before that read we fill a missing record with the result the
 * game actually calculated. Priority 500 so this lands ahead of Sable's own hook at the same call.
 */
@Mixin(value = Entity.class, priority = 500)
public abstract class SableCollisionGuardMixin {

  @Inject(method = "move", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/world/entity/Entity;setOnGroundWithMovement(ZLnet/minecraft/world/phys/Vec3;)V"))
  private void gg$fillMissingSableCollision(MoverType type, Vec3 movement, CallbackInfo ci) {
    SableCollisionGuard.fillIfMissing((Entity) (Object) this);
  }
}
