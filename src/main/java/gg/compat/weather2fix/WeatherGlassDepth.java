package gg.compat.weather2fix;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.LoggerFactory;

/**
 * Weather Glass puts another depth picture in place while the rain is drawn (so rain shows behind glass) and puts the full
 * one back afterwards. Create: Atmospherics takes over the drawing of the rain, and then "afterwards" never comes. In the
 * next frame Ars Nouveau's sky picture asks for the rain before any ground is drawn; Weather Glass puts last frame's depth
 * in place, and the whole ground around the player is thrown away as "hidden": it stays invisible until the rain is over.
 *
 * Here: the swap only happens between the water and the rain of the world itself, and it always ends after the rain.
 * Client only; everything runs on the render thread.
 */
public final class WeatherGlassDepth {
  /** The world's own water has been reached in this frame and its rain is still to come. */
  private static boolean rainToCome;
  /** The other depth picture is in place. */
  private static boolean swapped;
  private static MethodHandle putBack;
  private static boolean told;

  private WeatherGlassDepth() {}

  public static void init() {
    if (!ModList.get().isLoaded("weatherglass")) return;
    NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, RenderLevelStageEvent.class, WeatherGlassDepth::onStage);
  }

  private static void onStage(RenderLevelStageEvent e) {
    if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
    if (swapped) putBack();
    swapped = false;
    rainToCome = false;
  }

  private static void putBack() {
    try {
      if (putBack == null) putBack = MethodHandles.publicLookup().findStatic(Class.forName("com.duffopuffo.weatherglass.client.WeatherBehind"), "afterWeather", MethodType.methodType(void.class));
      putBack.invokeExact();
    } catch (Throwable t) {
      if (!told) LoggerFactory.getLogger("gg_compat_fixes").warn("Weather Glass: the depth picture could not be put back after the rain", t);
      told = true;
    }
  }

  /** The world's water is about to be drawn. */
  public static void beforeWater() {
    rainToCome = true;
    swapped = false;
  }

  /** @return false when somebody else than the world asks for the rain (a second picture of the sky) */
  public static boolean maySwap() {
    return rainToCome;
  }

  public static void didSwap(boolean done) {
    swapped = done;
  }

  /** @return false when nothing was swapped, so there is nothing to put back */
  public static boolean mayPutBack() {
    boolean was = swapped;
    swapped = false;
    return was;
  }
}
