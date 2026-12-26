package gg.compat.weather2fix.mixin.ships;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import gg.compat.weather2fix.ships.FarShips;
import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Create: Submarine keeps its own list of submarines. Without this, water pressure would crush a paused one. */
@Pseudo
@Mixin(targets = "com.maxenonyme.createsubmarine.submarine.util.SubLevelRegistry", remap = false)
abstract class SubmarineListMixin {
  @ModifyReturnValue(method = "getAll", at = @At("RETURN"), remap = false)
  private static Map<UUID, ?> gg$hidePaused(Map<UUID, ?> ships) {
    return FarShips.withoutPaused(ships);
  }
}
