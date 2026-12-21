package gg.compat.weather2fix.mixin.atmos;

import com.enzonic.aeronauticswinds.ocean.contact.SeaContact;
import gg.compat.weather2fix.AtmosDryPocket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dry rooms, caves and shafts below sea level are not the sea (see AtmosDryPocket). SeaContact.surface is the one
 * place Atmospherics asks "where is the sea surface for this entity"; answering "nowhere" (NaN) there makes its
 * in-water, eyes-in-water and swim changes step aside, and the vanilla tests apply. Server and client alike.
 */
@Pseudo
@Mixin(targets = "com.enzonic.aeronauticswinds.ocean.contact.SeaContact", remap = false)
public abstract class AtmosDryPocketMixin {
  @Inject(method = "surface", at = @At("RETURN"), cancellable = true, remap = false)
  private static void gg$dryPocket(Entity entity, CallbackInfoReturnable<Double> cir) {
    double surface = cir.getReturnValueD();
    if (Double.isNaN(surface) || entity instanceof Boat) return;
    SeaContact.Contact c = SeaContact.contact(entity);
    if (c.kind != 0) return; // only the open-sea case; deck wash and flood sheets have their own rules
    if (AtmosDryPocket.dry(entity)) {
      c.surface = Double.NaN;                 // the per-tick cache answers the same for the rest of this tick
      c.governed = Long.MIN_VALUE / 2;        // "not governed by the sea": vanilla splashes are allowed again
      cir.setReturnValue(Double.NaN);
    }
  }
}
