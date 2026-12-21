package gg.compat.weather2fix;

import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * Brass &amp; Arcana: Compat Fixes. Almost all of the work happens in the mixins under
 * {@code gg.compat.weather2fix.mixin}; this class only starts the client-side watcher for Create's moving parts on
 * ships (FlywheelWatch). The mod has no settings, commands or network messages.
 * (The class keeps its first name so that older notes and logs still point at it.)
 */
@Mod(Weather2PortalFix.MOD_ID)
public class Weather2PortalFix {
  public static final String MOD_ID = "gg_compat_fixes";

  public Weather2PortalFix() {
    if (FMLEnvironment.dist.isClient()) gg.compat.weather2fix.addons.FlywheelWatch.init();
  }
}
