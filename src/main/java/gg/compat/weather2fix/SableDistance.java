package gg.compat.weather2fix;

import net.minecraft.core.Position;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;

/**
 * Distance between two points when one of them may lie on a Sable ship. Ship blocks are stored millions of blocks
 * away from where the ship is seen, so a plain distance between a point hit on a ship and the player comes out as
 * tens of millions of blocks. Sable knows how to measure it (Sable.HELPER.distanceSquaredWithSubLevels); it is reached
 * by reflection so this mod also loads without Sable, and falls back to the plain distance.
 */
public final class SableDistance {
  private static Object helper;
  private static Method method;
  private static boolean tried;

  private SableDistance() {}

  public static double squared(Level level, Vec3 a, Vec3 b) {
    if (!tried) {
      tried = true;
      try {
        helper = Class.forName("dev.ryanhcode.sable.Sable").getField("HELPER").get(null);
        method = helper.getClass().getMethod("distanceSquaredWithSubLevels", Level.class, Position.class, Position.class);
      } catch (Throwable t) {
        method = null;
      }
    }
    if (method != null && level != null) {
      try {
        return (Double) method.invoke(helper, level, a, b);
      } catch (Throwable t) {
        method = null;
      }
    }
    return a.distanceToSqr(b);
  }
}
