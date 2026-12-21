package gg.compat.weather2fix.addons;

import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.lang.reflect.Method;

/**
 * Keeps Create's moving parts (shafts, cogwheels, propellers...) on screen. Client only. Two things went wrong:
 *
 * 1. With a shader pack on, Ocuwheel 1.0.2 draws those parts with shaders it writes itself. Next to Sable its shader
 *    for parts on a ship does not compile ("undefined variable flw_renderOrigin"); Flywheel then switches itself off
 *    in the middle of play and the parts on ships are gone. With that line repaired the parts come out white and
 *    glowing, in the world too. So next to Sable Ocuwheel is switched off (the same switch as its own command
 *    "/ocuwheel disable", which "/ocuwheel enable" undoes). Flywheel then does what it does without Ocuwheel: its fast
 *    renderer while shaders are off, Create's plain renderer while a pack is on. Both draw ships correctly.
 *
 * 2. When shaders are switched on or off in a loaded world, Flywheel changes renderer, but chunks that were built
 *    under the old one keep their old lists of which parts the fast renderer draws. Now and then the parts stayed
 *    invisible until the area was loaded again. One rebuild of the chunk meshes shortly after the change (what F3+A
 *    does) brings them back.
 */
public final class FlywheelWatch {
  private static Method backendOn;
  private static boolean noFlywheel, ocuwheelChecked, wasOn;
  private static Object level;
  private static int rebuildIn = -1, quiet;

  private FlywheelWatch() {}

  public static void init() {
    NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> tick());
  }

  private static void tick() {
    if (!ocuwheelChecked) { ocuwheelChecked = true; ocuwheelOffNextToSable(); }
    if (noFlywheel) return;
    Minecraft mc = Minecraft.getInstance();
    if (mc.level == null) { level = null; rebuildIn = -1; return; }
    boolean on;
    try {
      if (backendOn == null) backendOn = Class.forName("dev.engine_room.flywheel.api.backend.BackendManager").getMethod("isBackendOn");
      on = (Boolean) backendOn.invoke(null);
    } catch (Throwable t) {
      noFlywheel = true; // no Create in this pack, or another Flywheel version: nothing to watch
      return;
    }
    if (quiet > 0) quiet--;
    if (mc.level != level) { level = mc.level; wasOn = on; rebuildIn = -1; return; } // a world just loaded: built right from the start
    if (on != wasOn) { wasOn = on; if (quiet == 0) rebuildIn = 10; }                 // half a second for the shader loader to finish
    if (rebuildIn >= 0 && rebuildIn-- == 0) {
      quiet = 100; // never more than one rebuild in five seconds, whatever happens
      mc.levelRenderer.allChanged();
    }
  }

  private static void ocuwheelOffNextToSable() {
    try {
      ModList mods = ModList.get();
      if (!mods.isLoaded("ocuwheel") || !mods.isLoaded("sable")) return;
      String version = mods.getModContainerById("ocuwheel").map(c -> c.getModInfo().getVersion().toString()).orElse("");
      if (!version.equals("1.0.2")) return; // only the version this was checked with; a newer one gets its chance
      Class.forName("com.chaoscraft.ocuwheel.Ocuwheel").getMethod("setEnabled", boolean.class).invoke(null, false);
      System.out.println("[gg_compat_fixes] Ocuwheel 1.0.2 is switched off next to Sable: its shader for Create parts on ships does not compile."
          + " Create draws its moving parts the plain way while a shader pack is on.");
    } catch (Throwable ignored) {
      // Ocuwheel changed: leave it alone
    }
  }
}
