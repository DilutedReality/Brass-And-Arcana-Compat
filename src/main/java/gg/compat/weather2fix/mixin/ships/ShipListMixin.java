package gg.compat.weather2fix.mixin.ships;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import gg.compat.weather2fix.ships.FarShips;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Other mods don't get to see paused far ships, as if they were stored (see FarShips). */
@Mixin(value = ServerSubLevelContainer.class, remap = false)
abstract class ShipListMixin {
  @ModifyReturnValue(method = "getAllSubLevels", at = @At("RETURN"), remap = false)
  private List<ServerSubLevel> gg$hidePaused(List<ServerSubLevel> ships) {
    return FarShips.forCaller(((ServerSubLevelContainer) (Object) this).getLevel(), ships);
  }
}
