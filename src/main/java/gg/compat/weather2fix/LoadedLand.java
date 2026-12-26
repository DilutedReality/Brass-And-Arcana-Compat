package gg.compat.weather2fix;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** Whether the land at a place can be read right now, without the server loading or generating anything for it. */
public final class LoadedLand {

  private LoadedLand() {}

  /**
   * Level.hasChunkAt isn't enough: it already says yes when a chunk has only been asked for, and reading it then waits until
   * it is generated. getChunkNow only gives chunks that are ready, but on a server it answers nothing on other threads.
   */
  public static boolean ready(Level level, BlockPos pos) {
    return ready(level, pos.getX() >> 4, pos.getZ() >> 4);
  }

  /** The same for a chunk. */
  public static boolean ready(Level level, int chunkX, int chunkZ) {
    if (level instanceof ServerLevel server && !server.getServer().isSameThread()) return level.hasChunk(chunkX, chunkZ);
    return level.getChunkSource().getChunkNow(chunkX, chunkZ) != null;
  }
}
