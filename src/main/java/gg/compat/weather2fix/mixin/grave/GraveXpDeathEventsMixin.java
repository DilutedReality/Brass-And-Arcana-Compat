package gg.compat.weather2fix.mixin.grave;

import de.maxhenkel.gravestone.corelib.death.PlayerDeathEvent;
import de.maxhenkel.gravestone.events.DeathEvents;
import gg.compat.weather2fix.GraveXp;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;

/**
 * After Gravestone has tried to place a grave: if it did (it then calls removeDrops()), store the held-back XP
 * in that grave's Death record (the same object the grave keeps); if it didn't, GraveXp drops vanilla orbs.
 */
@Pseudo
@Mixin(value = DeathEvents.class, remap = false)
public abstract class GraveXpDeathEventsMixin {

  private static Method gg$isRemoveDrops;

  @Inject(method = "playerDeath(Lde/maxhenkel/gravestone/corelib/death/PlayerDeathEvent;)V", at = @At("RETURN"))
  private void gg$storeXp(PlayerDeathEvent event, CallbackInfo ci) {
    if (event.getPlayer() == null) return;
    boolean placed = false;
    try {
      if (gg$isRemoveDrops == null) {
        Method m = PlayerDeathEvent.class.getDeclaredMethod("isRemoveDrops");
        m.setAccessible(true);
        gg$isRemoveDrops = m;
      }
      placed = (boolean) gg$isRemoveDrops.invoke(event);
    } catch (ReflectiveOperationException ignored) {}
    int points = GraveXp.claimForGrave(event.getPlayer().getUUID(), placed);
    if (placed && points > 0) GraveXp.store(event.getDeath(), points);
  }
}
