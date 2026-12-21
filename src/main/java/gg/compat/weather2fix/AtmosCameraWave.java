package gg.compat.weather2fix;

import com.enzonic.aeronauticswinds.ocean.waves.OceanSurface;
import com.enzonic.aeronauticswinds.ocean.waves.OceanWaves;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Create: Atmospherics moves the sea surface with its waves: in a storm the troughs sink several blocks below sea level,
 * and boats, players and the drawn water all follow them. The game still decides "is the camera in water" from the
 * water blocks, which stay at sea level. So riding a boat through a trough put the camera inside sea-level water blocks
 * while the drawn wave surface was below it: the whole screen turned to underwater fog ("vanilla boats are cooked").
 * Here the camera counts as out of the water when it is above the real wave surface of that spot of open sea.
 * Render thread only.
 */
public final class AtmosCameraWave {
  /** How far above or below the resting sea surface waves can move the camera. */
  private static final double RANGE = 20.0;
  private static final OceanWaves.Sample SCRATCH = new OceanWaves.Sample();
  private static boolean failed;

  private AtmosCameraWave() {}

  public static boolean aboveWave(Camera camera) {
    if (failed) return false;
    try {
      Level level = Minecraft.getInstance().level;
      if (level == null) return false;
      Vec3 p = camera.getPosition();
      double rest = OceanWaves.seaSurface();
      if (Double.isNaN(rest) || p.y < rest - RANGE || p.y > rest + RANGE) return false;
      double surface = OceanSurface.surfaceY(level, p.x, p.z, SCRATCH);
      return !Double.isNaN(surface) && p.y > surface + 0.05; // NaN: not open sea (lakes, rivers, caves)
    } catch (Throwable t) {
      failed = true; // another Atmospherics version: leave the camera alone
      return false;
    }
  }
}
