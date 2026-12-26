package gg.compat.weather2fix.ships;

import java.util.Arrays;
import java.util.function.BiPredicate;
import net.neoforged.fml.ModList;
import org.slf4j.LoggerFactory;

/**
 * Checks once that everything far ships hooks into still exists and that our hooks are really in there. After a mod update
 * that renamed something, far ships switch themselves off: a ship that is kept loaded but not really paused could burn its
 * fuel, drift off or be crushed.
 */
final class Hooks {
  private Hooks() {}

  static boolean inPlace() {
    String sable = "dev.ryanhcode.sable.";
    String missing = !has(sable + "sublevel.system.SubLevelPhysicsSystem", "updatePose", "tick") ? "Sable's physics"
        : !has(sable + "sublevel.ServerSubLevel", "prePhysicsTick", "applyQueuedForces") ? "Sable's ships"
        : !has(sable + "sublevel.system.ticket.PhysicsChunkTicketManager", "isChunkLoadedEnough") ? "Sable's land check"
        : !has(sable + "api.sublevel.ServerSubLevelContainer", "getAllSubLevels") ? "Sable's list of ships"
        : !has(sable + "sublevel.storage.holding.SubLevelHoldingChunkMap", "gg$allHoldingSubLevels", "gg$loadedHoldingChunks") ? "Sable's list of stored ships"
        : !hooked(sable + "sublevel.system.SubLevelPhysicsSystem", "gg$holdPaused", "gg$noEngines") ? "Sable's physics"
        : !hooked(sable + "sublevel.ServerSubLevel", "gg$noForces") ? "Sable's ships"
        : !hooked(sable + "sublevel.system.ticket.PhysicsChunkTicketManager", "gg$farShipLand") ? "Sable's land check"
        : !hooked(sable + "api.sublevel.ServerSubLevelContainer", "gg$hidePaused") ? "Sable's list of ships"
        : ModList.get().isLoaded("create_submarine")
            && !has("com.maxenonyme.createsubmarine.submarine.util.SubLevelRegistry", "getAll") ? "Create: Submarine's list of ships"
        : !LeaveAlone.known() ? "Loconautics or Create: Submarine"
        : null;
    if (missing != null) LoggerFactory.getLogger("gg_compat_fixes").warn("Far ships are off: {} changed in an update", missing);
    return missing == null;
  }

  private static boolean has(String type, String... names) {
    return methods(type, names, String::equals);
  }

  /** Mixin puts its own text around the names of our methods. */
  private static boolean hooked(String type, String... names) {
    return methods(type, names, String::contains);
  }

  private static boolean methods(String type, String[] names, BiPredicate<String, String> same) {
    try {
      var methods = Class.forName(type).getDeclaredMethods();
      return Arrays.stream(names).allMatch(n -> Arrays.stream(methods).anyMatch(m -> same.test(m.getName(), n)));
    } catch (ClassNotFoundException | LinkageError e) {
      return false;
    }
  }
}
