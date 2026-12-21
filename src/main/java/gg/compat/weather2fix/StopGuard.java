package gg.compat.weather2fix;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Makes a stopping server (or singleplayer world) actually stop.
 *
 * Minecraft 1.21.1 can hang for good in "Saving worlds": a chunk that is asked to unload while it is still taking
 * part in world generation is retried at once, over and over, on the server thread
 * (ChunkMap.scheduleUnload: "not ready for saving -> schedule again"). While the server runs normally the retries only
 * eat the spare time of every tick. While it is stopping they never give the thread back, so the generation step the
 * chunk waits for can never finish: the server spins at 100% of a core for ever, saves nothing more, and has to be
 * killed (seen on 2026-11-16 during world pregeneration: 2,600 chunks, no progress for 6 minutes).
 *
 * Two parts (mixins in mixin/server):
 *  - a chunk that is not ready is retried once per tick instead of in a tight loop, so the generation work it waits
 *    for gets to run (ChunkUnloadSpinMixin). This alone ends a normal stop within a second or two.
 *  - if chunks are still not ready after PATIENCE of stopping, they are saved as they are (ChunkHolderStopMixin), and a
 *    little later the server stops waiting for them altogether (ChunkUnloadSpinMixin.hasWork). A half-generated chunk
 *    simply finishes generating the next time it is loaded.
 */
public final class StopGuard {
  private static final Logger LOG = LoggerFactory.getLogger("gg_compat_fixes");
  private static final long PATIENCE = 20_000_000_000L, LAST_CALL = 40_000_000_000L;
  private static volatile long stoppingSince;
  private static volatile boolean saidSave, saidGiveUp;

  private StopGuard() {}

  public static void stopBegins() { saidSave = false; saidGiveUp = false; stoppingSince = Math.max(1L, System.nanoTime()); }

  public static void stopEnds() { stoppingSince = 0L; }

  /** The server has been stopping for 20 seconds: chunks still busy with world generation are saved as they are. */
  public static boolean saveAsIs() {
    long t = stoppingSince;
    if (t == 0L || System.nanoTime() - t < PATIENCE) return false;
    if (!saidSave) { saidSave = true; LOG.warn("Stopping: some chunks are still busy with world generation after 20 s; saving them as they are."); }
    return true;
  }

  /** The server has been stopping for 40 seconds: stop waiting for chunk work that will not finish. */
  public static boolean stopWaiting() {
    long t = stoppingSince;
    if (t == 0L || System.nanoTime() - t < LAST_CALL) return false;
    if (!saidGiveUp) { saidGiveUp = true; LOG.warn("Stopping: chunk work is still pending after 40 s; saving everything and shutting down anyway."); }
    return true;
  }
}
