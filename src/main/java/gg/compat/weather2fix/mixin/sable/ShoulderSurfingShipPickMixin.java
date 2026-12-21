package gg.compat.weather2fix.mixin.sable;

import gg.compat.weather2fix.SableDistance;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Shoulder Surfing's crosshair looks for what the camera points at. When that is a block of a Sable ship, the hit
 * point is in the ship's storage coordinates (millions of blocks away), the distance to the player comes out as
 * 20-30 million blocks, and the entity search that follows covers a box that big. Sable refuses the box and writes an
 * error with a full stack trace - every frame, thousands of lines a minute in third person near a ship.
 * Sable ships a fix for this, but it targets the class where Shoulder Surfing used to keep this code
 * (client.ObjectPicker; since 5.x it is client.world.phys.ObjectPicker), so it no longer applies. Same fix, new place.
 */
@Pseudo
@Mixin(targets = "com.github.exopandora.shouldersurfing.client.world.phys.ObjectPicker", remap = false)
public abstract class ShoulderSurfingShipPickMixin {
  @Redirect(method = "pick", remap = false, require = 0,
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;distanceTo(Lnet/minecraft/world/phys/Vec3;)D", remap = false))
  private double gg$shipAwareDistance(Vec3 from, Vec3 to) {
    return Math.sqrt(SableDistance.squared(Minecraft.getInstance().level, from, to));
  }

  @Redirect(method = "pickEntities", remap = false, require = 0,
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;distanceToSqr(Lnet/minecraft/world/phys/Vec3;)D", remap = false))
  private double gg$shipAwareDistanceSqr(Vec3 from, Vec3 to) {
    return SableDistance.squared(Minecraft.getInstance().level, from, to);
  }
}
