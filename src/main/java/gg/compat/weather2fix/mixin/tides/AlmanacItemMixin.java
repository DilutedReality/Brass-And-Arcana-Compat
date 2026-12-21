package gg.compat.weather2fix.mixin.tides;

import dev.ashok.sablewaves.WavesConfig;
import dev.ashok.sablewaves.sea.AlmanacItem;
import gg.compat.weather2fix.AtmosTides;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Sable Waves' Sea Almanac shows Create: Atmospherics' tides, like the Tide Clock. See {@link AtmosTides}. */
@Pseudo
@Mixin(value = AlmanacItem.class, remap = false)
public abstract class AlmanacItemMixin {

  @Redirect(method = "use", at = @At(value = "FIELD", target = "Ldev/ashok/sablewaves/WavesConfig;tidesEnabled:Z", opcode = 180))
  private boolean gg$tidesOn(WavesConfig cfg) {
    return AtmosTides.available() || cfg.tidesEnabled;
  }

  @Redirect(method = "use", at = @At(value = "FIELD", target = "Ldev/ashok/sablewaves/WavesConfig;tideCyclesPerDay:D", opcode = 180))
  private double gg$cycles(WavesConfig cfg) {
    return AtmosTides.available() ? AtmosTides.cyclesPerDay() : cfg.tideCyclesPerDay;
  }

  @Redirect(method = "use", at = @At(value = "FIELD", target = "Ldev/ashok/sablewaves/WavesConfig;tidePhaseHours:D", opcode = 180))
  private double gg$phase(WavesConfig cfg) {
    return AtmosTides.available() ? AtmosTides.phaseHours() : cfg.tidePhaseHours;
  }

  @Redirect(method = "use", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getDayTime()J"))
  private long gg$time(Level level) {
    return AtmosTides.available() ? AtmosTides.seaTime(level) : level.getDayTime();
  }

  @Redirect(method = "use", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getMoonPhase()I"))
  private int gg$moon(Level level) {
    return AtmosTides.available() ? AtmosTides.moonPhase(level) : level.getMoonPhase();
  }
}
