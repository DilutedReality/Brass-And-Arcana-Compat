package gg.compat.weather2fix.mixin.ships;

import dev.ryanhcode.sable.sublevel.system.ticket.PhysicsChunkTicketManager;
import gg.compat.weather2fix.ships.FarShips;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Land kept for a far ship counts as loaded, so Sable doesn't store the ship (see FarShips). */
@Mixin(value = PhysicsChunkTicketManager.class, remap = false)
abstract class TicketManagerMixin {
  @Inject(method = "isChunkLoadedEnough", at = @At("HEAD"), cancellable = true, remap = false)
  private static void gg$farShipLand(ServerLevel level, int chunkX, int chunkZ, CallbackInfoReturnable<Boolean> cir) {
    if (FarShips.keepsLand(level, chunkX, chunkZ)) cir.setReturnValue(true);
  }
}
