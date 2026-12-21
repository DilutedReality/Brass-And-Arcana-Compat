package gg.compat.weather2fix;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/**
 * Create: Atmospherics decides whether an entity is "in the sea" from the wave surface alone: in any column it counts
 * as sea, everything below the surface is in water (MixinEntityWaveWater: depth = surface - y). It never looks at the
 * blocks the entity is actually standing in, so a dry room, cave or shaft below sea level with ocean above or beside
 * it counted as underwater: players got the swim pose and lost air in drained underwater bases, mobs there drowned
 * and dropped items floated.
 *
 * The wave surface only replaces the real water test near the real water line, where crests and troughs move it. An
 * entity whose feet are below the top layer of sea water is in the sea only if the part of its body below that line
 * really is in water blocks; otherwise the vanilla test (its own blocks) decides.
 */
public final class AtmosDryPocket {
  private AtmosDryPocket() {}

  /** True when the entity is below the sea's top water layer but (partly) in air there: vanilla decides, not the waves. */
  public static boolean dry(Entity e) {
    Level level = e.level();
    double y = e.getY();
    double line = level.getSeaLevel() - 1.0; // the top layer of sea water starts here; its surface is 0.89 higher
    if (y >= line) return false;             // at the surface: crests, troughs and tides are Atmospherics' business
    double top = Math.min(y + e.getBbHeight() - 0.05, line + 0.75);
    BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
    double x = e.getX(), z = e.getZ();
    for (double yy = y + 0.1; ; yy += 0.9) {
      if (yy > top) yy = top;
      p.set(x, yy, z);
      if (!level.getFluidState(p).is(FluidTags.WATER)) return true;
      if (yy >= top) return false;
    }
  }
}
