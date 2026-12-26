package gg.compat.weather2fix.mixin.ships;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunkMap;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelStorage;
import gg.compat.weather2fix.ships.FarShips;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Remembers where ships are stored, so a far ship can be loaded again (see FarShips). */
@Mixin(value = SubLevelHoldingChunkMap.class, remap = false)
abstract class HoldingChunkMapMixin {
  @Shadow @Final private ServerLevel level;

  @Inject(method = "setDirty", at = @At("HEAD"), remap = false)
  private void gg$noteStored(ChunkPos pos, CallbackInfo ci) {
    FarShips.noteStored(this.level, pos);
  }

  @WrapOperation(method = "saveAll", remap = false, at = @At(value = "INVOKE", remap = false,
      target = "Ldev/ryanhcode/sable/sublevel/storage/serialization/SubLevelStorage;attemptRemoveHoldingChunk(Lnet/minecraft/world/level/ChunkPos;)V"))
  private void gg$forgetStored(SubLevelStorage storage, ChunkPos pos, Operation<Void> original) {
    original.call(storage, pos);
    FarShips.forgetStored(this.level, pos);
  }
}
