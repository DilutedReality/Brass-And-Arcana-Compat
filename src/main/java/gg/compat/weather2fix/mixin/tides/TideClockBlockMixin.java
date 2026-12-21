package gg.compat.weather2fix.mixin.tides;

import dev.ashok.sablewaves.WavesConfig;
import dev.ashok.sablewaves.sea.TideClockBlock;
import gg.compat.weather2fix.AtmosTides;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Sable Waves' Tide Clock reads Create: Atmospherics' tides (Sable Waves' own tides are off in this pack).
 * See {@link AtmosTides} for the maths.
 */
@Pseudo
@Mixin(value = TideClockBlock.class, remap = false)
public abstract class TideClockBlockMixin {

  @Redirect(method = "useWithoutItem", at = @At(value = "FIELD", target = "Ldev/ashok/sablewaves/WavesConfig;tidesEnabled:Z", opcode = 180))
  private boolean gg$tidesOn(WavesConfig cfg) {
    return AtmosTides.available() || cfg.tidesEnabled;
  }

  @Redirect(method = "useWithoutItem", at = @At(value = "FIELD", target = "Ldev/ashok/sablewaves/WavesConfig;tideCyclesPerDay:D", opcode = 180))
  private double gg$cycles(WavesConfig cfg) {
    return AtmosTides.available() ? AtmosTides.cyclesPerDay() : cfg.tideCyclesPerDay;
  }

  @Redirect(method = "useWithoutItem", at = @At(value = "FIELD", target = "Ldev/ashok/sablewaves/WavesConfig;tidePhaseHours:D", opcode = 180))
  private double gg$phase(WavesConfig cfg) {
    return AtmosTides.available() ? AtmosTides.phaseHours() : cfg.tidePhaseHours;
  }

  @Redirect(method = "useWithoutItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getDayTime()J"))
  private long gg$time(Level level) {
    return AtmosTides.available() ? AtmosTides.seaTime(level) : level.getDayTime();
  }

  @Redirect(method = "useWithoutItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getMoonPhase()I"))
  private int gg$moon(Level level) {
    return AtmosTides.available() ? AtmosTides.moonPhase(level) : level.getMoonPhase();
  }
}
