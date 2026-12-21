package gg.compat.weather2fix.mixin.server;

import gg.compat.weather2fix.StopGuard;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.function.BooleanSupplier;

/**
 * See StopGuard. ChunkMap.scheduleUnload queues "unload this chunk"; when the chunk is not ready for saving (it still
 * takes part in world generation) the queued step just schedules itself again, at once, and the unload queue is run
 * until it is empty or the tick runs out of time - a tight loop that a stopping server (unlimited time) never leaves.
 * Here such a chunk is put aside and tried again at the next round instead.
 */
@Mixin(ChunkMap.class)
public abstract class ChunkUnloadSpinMixin {
  @Shadow @Final public Long2ObjectLinkedOpenHashMap<ChunkHolder> pendingUnloads;

  @Shadow protected abstract void scheduleUnload(long chunkPos, ChunkHolder chunkHolder);

  @Unique private final ArrayList<ChunkHolder> gg$unloadRetry = new ArrayList<>();

  @Inject(method = "scheduleUnload", at = @At("HEAD"), cancellable = true)
  private void gg$noSpin(long chunkPos, ChunkHolder holder, CallbackInfo ci) {
    if (holder.getSaveSyncFuture().isDone() && !holder.isReadyForSaving()) {
      gg$unloadRetry.add(holder);
      ci.cancel();
    }
  }

  @Inject(method = "processUnloads", at = @At("HEAD"))
  private void gg$retryUnloads(BooleanSupplier hasMoreTime, CallbackInfo ci) {
    if (gg$unloadRetry.isEmpty()) return;
    ChunkHolder[] again = gg$unloadRetry.toArray(new ChunkHolder[0]);
    gg$unloadRetry.clear();
    for (ChunkHolder holder : again) {
      long pos = holder.getPos().toLong();
      if (pendingUnloads.get(pos) == holder) scheduleUnload(pos, holder); // still waiting to unload (not taken back into use)
    }
  }

  /** A stopping server waits until no chunk work is left; after 40 seconds it saves what it has and stops. */
  @Inject(method = "hasWork", at = @At("RETURN"), cancellable = true)
  private void gg$stopWaiting(CallbackInfoReturnable<Boolean> cir) {
    if (cir.getReturnValueZ() && StopGuard.stopWaiting()) cir.setReturnValue(false);
  }
}
