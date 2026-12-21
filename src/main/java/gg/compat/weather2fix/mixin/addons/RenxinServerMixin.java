package gg.compat.weather2fix.mixin.addons;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Create: Renxin 1.0.0 (cannon gun sight and gunner seat, Circuits & Sigils) finds out whether it runs on a player's
 * game by loading net.minecraft.client.Minecraft and catching "class not found". On a dedicated server NeoForge
 * refuses that class with a different error, which the mod does not catch, so the server stopped at startup.
 * On a server its client part (sight overlay, camera, mouse) is simply skipped; blocks, items and networking stay.
 */
@Pseudo
@Mixin(targets = "com.renxin.Createrenxin", remap = false)
public abstract class RenxinServerMixin {
  @Inject(method = "registerClient", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
  private static void gg$noClientOnServer(IEventBus bus, CallbackInfo ci) {
    if (FMLEnvironment.dist.isDedicatedServer()) ci.cancel();
  }
}
