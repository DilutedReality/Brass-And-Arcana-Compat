package gg.compat.weather2fix.mixin.atmos;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Create: Atmospherics waves push floating things around. That also caught fishing bobbers and the fish being
 * reeled in, so on boats the catch got shoved away from the player. Bobbers and items younger than 3 seconds
 * (a fresh catch or drop) now ignore the waves and use vanilla water, so a reeled-in fish flies straight to you.
 */
@Pseudo
@Mixin(targets = "com.enzonic.aeronauticswinds.ocean.contact.SeaContact", remap = false)
public abstract class SeaContactFishingMixin {
  @Inject(method = "governs", at = @At("HEAD"), cancellable = true, remap = false)
  private static void gg$skipFishing(Entity entity, CallbackInfoReturnable<Boolean> cir) {
    if (entity instanceof FishingHook || entity.getClass().getSimpleName().contains("FishingHook") // vanilla and Tide hooks
        || entity instanceof ItemEntity item && item.getAge() < 60) cir.setReturnValue(false);
  }
}
