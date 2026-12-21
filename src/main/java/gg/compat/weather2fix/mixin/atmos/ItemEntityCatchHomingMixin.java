package gg.compat.weather2fix.mixin.atmos;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A reeled-in catch is aimed at where the player stood when they reeled in. On a bobbing boat (or a moving ship)
 * the player has moved by the time it arrives, so it could land short. For its first 2 seconds, an item that is
 * flying toward a nearby player holding a fishing rod (vanilla or Tide) is steered gently toward where that player
 * is now. The vanilla arc stays; it only corrects on the way in. Server side, nothing else is touched.
 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityCatchHomingMixin {
  @Inject(method = "tick", at = @At("TAIL"))
  private void gg$homeToAngler(CallbackInfo ci) {
    ItemEntity self = (ItemEntity) (Object) this;
    if (self.level().isClientSide || self.getAge() > 40 || self.isRemoved()) return;
    Vec3 v = self.getDeltaMovement();
    if (v.lengthSqr() < 0.01) return; // only items in flight
    Player best = null; double bestD = 24 * 24;
    for (Player p : self.level().players()) {
      if (p.isSpectator() || !(holdsRod(p.getMainHandItem()) || holdsRod(p.getOffhandItem()))) continue;
      double d = p.distanceToSqr(self);
      if (d < bestD) { bestD = d; best = p; }
    }
    if (best == null || bestD < 1.5 * 1.5) return;
    Vec3 to = best.position().add(0, best.getBbHeight() * 0.5, 0).subtract(self.position());
    if (v.normalize().dot(to.normalize()) < 0.3) return; // not heading to this player: not their catch
    double speed = Math.max(v.length(), 0.35);
    Vec3 want = to.normalize().scale(speed);
    // blend 15% per tick toward the player, keeping most of the natural arc (incl. gravity)
    self.setDeltaMovement(v.x + (want.x - v.x) * 0.15, v.y + (want.y - v.y) * 0.10, v.z + (want.z - v.z) * 0.15);
  }

  private static boolean holdsRod(ItemStack s) {
    return !s.isEmpty() && (s.getItem() instanceof FishingRodItem || s.is(Tags.Items.TOOLS_FISHING_ROD));
  }
}
