package gg.compat.weather2fix.mixin.atmos;

import gg.compat.weather2fix.EndVoid;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Create: Atmospherics' End rescue: a player falling below the End islands is carried back up in their own game, and
 * the server adds Slow Falling and, as a last resort, a teleport. With the setting endVoid.staysDeadly both sides
 * leave the player to fall (see {@link EndVoid}); off by default.
 */
@Pseudo
@Mixin(targets = "com.enzonic.aeronauticswinds.sky.EndRescue", remap = false)
public abstract class AtmosEndVoidMixin {
  @Inject(method = "tick", at = @At("HEAD"), cancellable = true, remap = false)
  private static void gg$voidStaysDeadly(Player player, CallbackInfo ci) {
    if (EndVoid.staysDeadly()) ci.cancel();
  }
}
