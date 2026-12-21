package gg.compat.weather2fix.mixin.watut;

import com.corosus.watut.particle.ParticleStatic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * WATUT moves the "what they are doing" particles around other players once per tick and then also resets the
 * particle's previous position to the new one. That turns off the game's frame-to-frame smoothing, so the particles
 * step 20 times a second; on a moving Sable ship that shows up as jitter next to the (smoothly drawn) player.
 * The particle already remembers its old position from its own tick, so skipping the reset lets it glide like the
 * player does. Players only.
 */
@Pseudo
@Mixin(targets = "com.corosus.watut.PlayerStatusManagerClient", remap = false)
public abstract class WatutParticleSmoothMixin {
  @Redirect(method = "tickOtherPlayerClient", remap = false,
      at = @At(value = "INVOKE", target = "Lcom/corosus/watut/particle/ParticleStatic;setPosPrev(DDD)V", remap = false))
  private void gg$keepSmoothing(ParticleStatic particle, double x, double y, double z) {
    // intentionally empty: keep the position the particle had last tick so rendering interpolates
  }
}
