package gg.compat.weather2fix.ships;

import java.lang.reflect.Field;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.LoggerFactory;

/** Reads from SSRD how far each player wants to see ships. Without SSRD nobody sees far ships, so the answer is 0. */
final class Ssrd {
  private static final Field RANGES = field("net.ranold.ssrd.ssrd", "playerRequestedRanges"); // Map<UUID or ServerPlayer, Integer>, in chunks
  private static final Field DEFAULT = field("net.ranold.ssrd.Config", "physicsTrackingRange"); // double, in blocks

  private Ssrd() {}

  /** The player's SSRD distance in chunks; 0 when their game has no SSRD. */
  static int distance(ServerPlayer player) {
    if (RANGES == null) return 0;
    try {
      Map<?, ?> ranges = (Map<?, ?>) RANGES.get(null);
      Object chunks = ranges.get(player.getUUID());
      if (chunks == null) chunks = ranges.get(player); // SSRD 1.8.8 and older keep them by player
      if (chunks instanceof Integer i) return i;
      // in singleplayer SSRD uses its own setting
      if (DEFAULT != null && player.getServer() != null && player.getServer().isSingleplayer()) return (int) (DEFAULT.getDouble(null) / 16);
    } catch (IllegalAccessException | RuntimeException e) {
      return 0;
    }
    return 0;
  }

  private static Field field(String type, String name) {
    try {
      return Class.forName(type).getField(name);
    } catch (ClassNotFoundException e) {
      return null; // SSRD isn't installed
    } catch (ReflectiveOperationException | LinkageError e) {
      LoggerFactory.getLogger("gg_compat_fixes").warn("Far ships: SSRD's {}.{} is gone, far ships are stored as before", type, name);
      return null;
    }
  }
}
