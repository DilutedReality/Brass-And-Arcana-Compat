package gg.compat.weather2fix.mixin.ships;

import dev.ryanhcode.sable.sublevel.storage.HoldingSubLevel;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunk;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunkMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read access to Sable's list of stored ships (see FarShips). */
@Mixin(value = SubLevelHoldingChunkMap.class, remap = false)
public interface HoldingChunkMapAccess {
  @Accessor(value = "allHoldingSubLevels", remap = false)
  Object2ObjectMap<UUID, HoldingSubLevel> gg$allHoldingSubLevels();

  @Accessor(value = "loadedHoldingChunks", remap = false)
  Long2ObjectMap<SubLevelHoldingChunk> gg$loadedHoldingChunks();
}
