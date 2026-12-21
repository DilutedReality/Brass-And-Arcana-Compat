package gg.compat.weather2fix;

import net.minecraft.world.level.Level;

/**
 * Lets Sable Waves' Tide Clock and Sea Almanac read Create: Atmospherics' tides (the ones you actually see),
 * since Sable Waves' own tides are switched off in this pack to avoid doubled waves.
 *
 * Both mods use the same shape of tide: height = amplitude * cos(angle), rising while sin(angle) < 0.
 *   Sable Waves:  angle = 2pi * cyclesPerDay * (time / 24000 + phaseHours / 24)
 *   Atmospherics: angle = 2pi * (time - FIRST_HIGH) / PERIOD, with time = Atmospherics' own sea clock
 * so Sable Waves' maths gives Atmospherics' tide when fed Atmospherics' clock and these two numbers:
 *   cyclesPerDay = 24000 / PERIOD,  phaseHours = -FIRST_HIGH * 24 / 24000.
 * Spring/neap: Atmospherics peaks every 4 days (day % 4 == 0); Sable Waves labels by an 8-step moon phase
 * where phases 0 and 4 are spring, 2 and 6 neap, so phase = day % 8 lines the labels up.
 */
public final class AtmosTides {
  private AtmosTides() {}

  private static Boolean present;

  /** Create: Atmospherics is installed (its classes load). */
  public static boolean available() {
    if (present == null) {
      try {
        Class.forName("com.enzonic.aeronauticswinds.ocean.waves.Tides", false, AtmosTides.class.getClassLoader());
        Class.forName("com.enzonic.aeronauticswinds.ocean.waves.OceanSurface", false, AtmosTides.class.getClassLoader());
        present = true;
      } catch (Throwable t) {
        present = false;
      }
    }
    return present;
  }

  /** Atmospherics' sea clock, in ticks. */
  public static long seaTime(Level level) {
    return (long) Math.floor(com.enzonic.aeronauticswinds.ocean.waves.OceanSurface.ticks(level));
  }

  public static double cyclesPerDay() {
    return 24000.0 / com.enzonic.aeronauticswinds.ocean.waves.Tides.PERIOD;
  }

  public static double phaseHours() {
    return -com.enzonic.aeronauticswinds.ocean.waves.Tides.FIRST_HIGH * 24.0 / 24000.0;
  }

  /** An 8-step "moon phase" whose spring/neap labels match Atmospherics' 4-day spring cycle. */
  public static int moonPhase(Level level) {
    return (int) Math.floorMod(Math.floorDiv(seaTime(level), 24000L), 8L);
  }
}
