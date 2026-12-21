package gg.compat.weather2fix;

import dev.ryanhcode.sable.sublevel.entity_collision.SubLevelEntityCollision;
import java.lang.reflect.Field;
import java.util.HashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/** See SableCollisionGuardMixin. Kept outside the mixin package (mixin packages may not hold normal classes). */
public final class SableCollisionGuard {
  private static Field field;
  private static boolean disabled, announced;

  private SableCollisionGuard() {}

  public static void fillIfMissing(Entity e) {
    if (disabled) return;
    try {
      if (field == null) {
        field = Entity.class.getDeclaredField("sable$collisionInfo"); // added to Entity by Sable's mixin
        field.setAccessible(true);
      }
      if (field.get(e) != null) return;
      SubLevelEntityCollision.CollisionInfo info = new SubLevelEntityCollision.CollisionInfo();
      info.horizontalCollision = e.horizontalCollision;
      info.verticalCollision = e.verticalCollision;
      info.verticalCollisionBelow = e.verticalCollisionBelow;
      info.minorHorizontalCollision = e.minorHorizontalCollision;
      info.preDeltaMovement = e.getDeltaMovement();
      info.motion = Vec3.ZERO;
      info.inheritedMotion = Vec3.ZERO;
      info.firstCollisions = new HashMap<>();
      field.set(e, info);
      if (!announced) {
        announced = true;
        LoggerFactory.getLogger("gg_compat_fixes/sable").info(
            "Filled a missing Sable collision record for {} (moving through a portal) - this used to crash the server", e.getType());
      }
    } catch (NoSuchFieldException | NoClassDefFoundError missingSable) {
      disabled = true; // Sable not installed / changed: nothing to guard
    } catch (Throwable t) {
      disabled = true;
      LoggerFactory.getLogger("gg_compat_fixes/sable").error("Sable collision guard disabled after an error", t);
    }
  }
}
