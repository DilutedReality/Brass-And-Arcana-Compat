package gg.compat.weather2fix.mixin.server;

import gg.compat.weather2fix.StopGuard;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** See StopGuard: notes when the server (or a singleplayer world) starts and finishes stopping. */
@Mixin(MinecraftServer.class)
public abstract class ServerStopClockMixin {
  @Inject(method = "stopServer", at = @At("HEAD"))
  private void gg$stopBegins(CallbackInfo ci) {
    StopGuard.stopBegins();
  }

  @Inject(method = "stopServer", at = @At("RETURN"))
  private void gg$stopEnds(CallbackInfo ci) {
    StopGuard.stopEnds();
  }
}
