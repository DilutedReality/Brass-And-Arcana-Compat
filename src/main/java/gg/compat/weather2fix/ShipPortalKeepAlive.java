package gg.compat.weather2fix;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Ships flown into an Immersive Portals portal often froze just short of it: the players on board cross the portal a
 * moment before the hull does, and with nobody left on that side the chunks around the ship stop ticking, so Sable
 * holds the ship in place and it never reaches the portal. While a ship is moving near a portal we keep the chunks
 * around it ticking for a few seconds, so it can finish the crossing on its own. Needs Sable + Immersive Portals.
 */
@EventBusSubscriber(modid = "gg_compat_fixes")
public final class ShipPortalKeepAlive {
  private static final int INTERVAL_TICKS = 10;
  private static Boolean available;

  private ShipPortalKeepAlive() {}

  @SubscribeEvent
  public static void onServerTick(ServerTickEvent.Post event) {
    if (available == null) {
      available = ModList.get().isLoaded("sable") && ModList.get().isLoaded("immersive_portals_core");
    }
    if (!available) return;
    long tick = event.getServer().getTickCount();
    if (tick % INTERVAL_TICKS != 0) return;
    try {
      ShipPortalKeepAliveImpl.tick(event.getServer(), tick);
    } catch (Throwable t) {
      available = false; // never let this break the server; log once and stop
      org.slf4j.LoggerFactory.getLogger("gg_compat_fixes/ships").error("Ship portal keep-alive disabled after an error", t);
    }
  }
}
