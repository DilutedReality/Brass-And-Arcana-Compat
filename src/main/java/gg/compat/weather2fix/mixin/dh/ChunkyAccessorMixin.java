package gg.compat.weather2fix.mixin.dh;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Distant Horizons 3.3.x binds a Chunky progress listener the first time any chunk reaches FULL.
 * On a new world that happens while the spawn area is generated, before Chunky has initialised,
 * so ChunkyProvider.get() throws "Chunky is not loaded." and the server crashes.
 *
 * DH sets its "listenerBound" flag before binding, so a failed bind would never be retried.
 * Instead, skip the whole setup until Chunky reports ready; DH calls it again on the next chunk.
 * Chunky is looked up reflectively so this mod has no hard dependency on it.
 */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.wrapperInterfaces.modAccessor.AbstractChunkyAccessor", remap = false)
public abstract class ChunkyAccessorMixin {

  @Inject(method = "tryRunFirstTimeSetup", at = @At("HEAD"), cancellable = true)
  private void gg$waitForChunky(CallbackInfo ci) {
    if (!gg$chunkyReady()) {
      ci.cancel();
    }
  }

  private static boolean gg$chunkyReady() {
    try {
      Class<?> provider = Class.forName("org.popcraft.chunky.ChunkyProvider");
      provider.getMethod("get").invoke(null);
      return true;
    } catch (java.lang.reflect.InvocationTargetException notLoadedYet) {
      return false; // ChunkyProvider.get() threw IllegalStateException
    } catch (ReflectiveOperationException | LinkageError chunkyMissing) {
      return false; // Chunky not installed: nothing to bind to
    }
  }
}
