package gg.compat.weather2fix.mixin.dhportal;

import com.seibel.distanthorizons.core.wrapperInterfaces.modAccessor.IIrisAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.lang.reflect.Method;

/**
 * Distant Horizons clears ALL of its LOD render data whenever "is an Iris shaderpack in use"
 * differs from the previous frame. Immersive Portals switches Iris shaders off while it draws the
 * view through a portal and back on afterwards, so with a portal on screen DH sees the state flip
 * constantly and rebuilds its far terrain over and over (huge lag, LODs vanish near portals).
 *
 * Fix: while Immersive Portals is in the middle of rendering a portal view, report the shader state
 * DH saw last frame, so only real toggles (the player turning shaders on/off) trigger a rebuild.
 */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.api.internal.ClientApi", remap = false)
public abstract class DhPortalShaderFlickerMixin {

  @Shadow
  private boolean irisShadersEnabledLastFrame;

  @Redirect(
      method = "renderLodLayer",
      at = @At(value = "INVOKE",
          target = "Lcom/seibel/distanthorizons/core/wrapperInterfaces/modAccessor/IIrisAccessor;isShaderPackInUse()Z"),
      require = 0)
  private boolean gg$stableShaderState(IIrisAccessor iris) {
    if (gg$isPortalRendering()) {
      return this.irisShadersEnabledLastFrame;
    }
    return iris.isShaderPackInUse();
  }

  @Unique
  private static Method gg$isRendering;
  @Unique
  private static boolean gg$lookupDone;

  @Unique
  private static boolean gg$isPortalRendering() {
    if (!gg$lookupDone) {
      gg$lookupDone = true;
      try {
        gg$isRendering = Class.forName("qouteall.imm_ptl.core.render.context_management.PortalRendering")
            .getMethod("isRendering");
      } catch (ReflectiveOperationException | LinkageError e) {
        gg$isRendering = null; // Immersive Portals not installed
      }
    }
    if (gg$isRendering == null) {
      return false;
    }
    try {
      return (boolean) gg$isRendering.invoke(null);
    } catch (ReflectiveOperationException e) {
      return false;
    }
  }
}
