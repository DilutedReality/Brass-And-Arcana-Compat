package gg.compat.weather2fix;

import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import qouteall.imm_ptl.core.portal.Portal;

/** Implementation of {@link ShipPortalKeepAlive}; only loaded when Sable and Immersive Portals are present. */
final class ShipPortalKeepAliveImpl {
  private static final Logger LOG = LoggerFactory.getLogger("gg_compat_fixes/ships");
  /** How long the chunks stay ticking after the last refresh: 10 s is plenty to finish a crossing. */
  private static final TicketType<ChunkPos> TICKET =
      TicketType.create("gg_ship_portal", Comparator.comparingLong(ChunkPos::toLong), 200);
  /** A ship this close to a portal (blocks, around its hull) counts as heading for it. */
  private static final double NEAR_PORTAL = 48.0;
  /** Moved at least this far since the last check (blocks per 10 ticks = 1 m/s) counts as moving. */
  private static final double MOVING = 0.5;
  private static final int MAX_RADIUS = 10;

  private static final Map<UUID, double[]> LAST_CENTER = new HashMap<>();
  private static final Set<UUID> ANNOUNCED = new HashSet<>();

  private ShipPortalKeepAliveImpl() {}

  static void tick(MinecraftServer server, long tick) {
    Set<UUID> seen = new HashSet<>();
    for (ServerLevel level : server.getAllLevels()) {
      ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
      if (container == null) continue;
      for (ServerSubLevel ship : container.getAllSubLevels()) {
        if (ship.isRemoved()) continue;
        UUID id = ship.getUniqueId();
        seen.add(id);
        BoundingBox3dc b = ship.boundingBox();
        double cx = (b.minX() + b.maxX()) / 2, cy = (b.minY() + b.maxY()) / 2, cz = (b.minZ() + b.maxZ()) / 2;
        double[] last = LAST_CENTER.put(id, new double[]{cx, cy, cz});
        if (last == null) continue;
        double dx = cx - last[0], dy = cy - last[1], dz = cz - last[2];
        if (dx * dx + dy * dy + dz * dz < MOVING * MOVING) continue; // parked or held: leave it alone

        AABB hull = new AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
        boolean nearPortal = false;
        for (Portal p : level.getEntitiesOfClass(Portal.class, hull.inflate(NEAR_PORTAL))) {
          if (p.getTeleportable() && p.getDestDim() != null) { nearPortal = true; break; }
        }
        if (!nearPortal) continue;

        // keep every chunk under the hull (plus a margin for the next few seconds of travel) entity-ticking:
        // a region ticket of radius r ticks entities r-2 chunks out from its centre
        double half = Math.max(b.maxX() - b.minX(), b.maxZ() - b.minZ()) / 2;
        int radius = Math.min(MAX_RADIUS, (int) Math.ceil(half / 16.0) + 4);
        ChunkPos centre = new ChunkPos((int) Math.floor(cx) >> 4, (int) Math.floor(cz) >> 4);
        level.getChunkSource().addRegionTicket(TICKET, centre, radius, centre, true); // forceTicks: also simulate, not just keep loaded
        if (ANNOUNCED.add(id)) {
          LOG.info("Keeping ship {} simulated near a portal in {} (chunk {}, radius {})",
              id, level.dimension().location(), centre, radius);
        }
      }
    }
    LAST_CENTER.keySet().retainAll(seen);
    ANNOUNCED.retainAll(seen);
  }
}
