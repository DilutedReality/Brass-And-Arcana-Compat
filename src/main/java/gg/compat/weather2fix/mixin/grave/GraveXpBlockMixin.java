package gg.compat.weather2fix.mixin.grave;

import de.maxhenkel.gravestone.GraveUtils;
import de.maxhenkel.gravestone.blocks.GraveStoneBlock;
import de.maxhenkel.gravestone.tileentity.GraveStoneTileEntity;
import gg.compat.weather2fix.GraveXp;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Gives a grave's stored XP back: to the player who breaks it (same person who gets the items), or as orbs on the
 * spot if the grave is destroyed any other way. Taking the XP clears it, so it can never be paid out twice.
 */
@Pseudo
@Mixin(value = GraveStoneBlock.class, remap = false)
public abstract class GraveXpBlockMixin {

  @Inject(method = "onDestroyedByPlayer", at = @At("HEAD"))
  private void gg$giveXpToBreaker(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest,
                                  FluidState fluid, CallbackInfoReturnable<Boolean> cir) {
    if (level.isClientSide || player == null) return;
    if (!GraveUtils.canBreakGrave(level, player, pos)) return; // same rule Gravestone uses for the items
    if (level.getBlockEntity(pos) instanceof GraveStoneTileEntity grave) {
      int points = GraveXp.take(grave.getDeath());
      if (points > 0) player.giveExperiencePoints(points);
    }
  }

  @Inject(method = "onRemove", at = @At("HEAD"))
  private void gg$dropXpIfDestroyed(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved, CallbackInfo ci) {
    if (!(level instanceof ServerLevel server) || state.is(newState.getBlock())) return;
    if (level.getBlockEntity(pos) instanceof GraveStoneTileEntity grave) {
      GraveXp.dropAt(server, pos, GraveXp.take(grave.getDeath()));
    }
  }
}
