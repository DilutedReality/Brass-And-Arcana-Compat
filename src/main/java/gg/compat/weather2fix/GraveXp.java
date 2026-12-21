package gg.compat.weather2fix;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.lang.reflect.Field;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Graves keep your XP (Gravestone records your level but never gives anything back).
 *
 * Flow: at death vanilla drops XP orbs BEFORE Gravestone collects items, so here the orbs are held back and
 * the player's FULL XP points are remembered. When Gravestone places the grave (see GraveXpDeathEventsMixin)
 * those points are stored in the grave; breaking the grave gives them to the player who breaks it
 * (GraveXpBlockMixin), and a grave destroyed any other way drops them as orbs. If no grave gets placed
 * (no room, keepInventory), the normal vanilla orbs are dropped instead: nothing is lost.
 * Without Gravestone installed nothing here runs: vanilla drops its XP orbs as usual.
 *
 * Stored in Gravestone's own Death.experience field as a NEGATIVE number, -(points + 1), so graves made before
 * this change (which hold a plain level number, 0 or more) are recognised and left alone.
 */
@EventBusSubscriber(modid = "gg_compat_fixes")
public final class GraveXp {
  private GraveXp() {}

  private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("gg_compat_fixes/grave");

  /** XP held back at death, waiting for Gravestone to place (or fail to place) the grave. */
  private record Pending(int points, int vanillaDrop, ServerLevel level, Vec3 pos, long tick) {}
  private static final Map<UUID, Pending> PENDING = new ConcurrentHashMap<>();

  // ------------------------------------------------------------------ XP maths (vanilla formulas)

  /** XP points needed to go from level {@code level} to the next. Same formula as Player.getXpNeededForNextLevel. */
  static int xpForLevel(int level) {
    return level >= 30 ? 112 + (level - 30) * 9 : level >= 15 ? 37 + (level - 15) * 5 : 7 + level * 2;
  }

  /** Every XP point the player has: all completed levels plus progress into the current one. */
  public static int totalPoints(ServerPlayer player) {
    long total = 0;
    for (int l = 0; l < player.experienceLevel; l++) total += xpForLevel(l);
    total += Math.round(player.experienceProgress * xpForLevel(player.experienceLevel));
    return (int) Math.min(Integer.MAX_VALUE - 2, Math.max(0, total));
  }

  // ------------------------------------------------------------------ death

  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void onXpDrop(LivingExperienceDropEvent event) {
    if (!net.neoforged.fml.ModList.get().isLoaded("gravestone")) return; // without Gravestone: vanilla XP orbs, untouched
    if (!(event.getEntity() instanceof ServerPlayer player)) return;
    if (!(player.level() instanceof ServerLevel level)) return;
    int points = totalPoints(player);
    if (points <= 0) return;
    // hold the orbs back; the grave decides what happens to the XP
    PENDING.put(player.getUUID(), new Pending(points, event.getDroppedExperience(), level, player.position(), level.getGameTime()));
    event.setDroppedExperience(0);
  }

  /** Called by the Gravestone hook once it knows whether a grave was placed. Returns the points to store, or 0. */
  public static int claimForGrave(UUID player, boolean gravePlaced) {
    Pending p = PENDING.remove(player);
    if (p == null) return 0;
    if (gravePlaced) {
      LOG.info("Stored {} XP points in the grave", p.points());
      return p.points();
    }
    dropVanilla(p); // no grave: behave exactly like vanilla
    return 0;
  }

  /** Safety net: anything not claimed within a few ticks (Gravestone never ran) drops as normal vanilla orbs. */
  @SubscribeEvent
  public static void onServerTick(ServerTickEvent.Post event) {
    if (PENDING.isEmpty()) return;
    for (Iterator<Map.Entry<UUID, Pending>> it = PENDING.entrySet().iterator(); it.hasNext(); ) {
      Pending p = it.next().getValue();
      if (p.level().getGameTime() - p.tick() >= 5 || p.level().getGameTime() < p.tick()) {
        it.remove();
        dropVanilla(p);
      }
    }
  }

  private static void dropVanilla(Pending p) {
    if (p.vanillaDrop() > 0) ExperienceOrb.award(p.level(), p.pos(), p.vanillaDrop());
  }

  // ------------------------------------------------------------------ the number stored in Gravestone's Death

  private static Field experienceField;

  private static Field field(Object death) throws ReflectiveOperationException {
    if (experienceField == null) {
      Field f = death.getClass().getDeclaredField("experience");
      f.setAccessible(true);
      experienceField = f;
    }
    return experienceField;
  }

  /** Store our points in the grave's Death record (encoded negative so old graves are not misread). */
  public static void store(Object death, int points) {
    if (death == null || points <= 0) return;
    try { field(death).setInt(death, -(points + 1)); } catch (ReflectiveOperationException e) { LOG.warn("Could not store grave XP", e); }
  }

  /** Take our points out of the grave's Death record (0 if none, or a grave from before this change). */
  public static int take(Object death) {
    if (death == null) return 0;
    try {
      Field f = field(death);
      int v = f.getInt(death);
      if (v >= 0) return 0;
      f.setInt(death, 0);
      return -v - 1;
    } catch (ReflectiveOperationException e) {
      LOG.warn("Could not read grave XP", e);
      return 0;
    }
  }

  /** Grave destroyed without a player (explosion, replaced...): drop the stored XP as orbs on the spot. */
  public static void dropAt(ServerLevel level, BlockPos pos, int points) {
    if (points > 0) ExperienceOrb.award(level, Vec3.atCenterOf(pos), points);
  }
}
