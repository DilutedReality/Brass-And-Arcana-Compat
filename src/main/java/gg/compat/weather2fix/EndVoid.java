package gg.compat.weather2fix;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The server's say on Create: Atmospherics' End rescue, in config/gg_compat_fixes-server.toml. NeoForge sends server
 * settings to every player who joins, which matters here: the rescue moves the player in their own game.
 */
public final class EndVoid {
  private static final ModConfigSpec.BooleanValue DEADLY;
  private static final ModConfigSpec SPEC;
  /** This world or server has sent its setting. NeoForge keeps the last server's values until the next ones arrive. */
  private static volatile boolean known;

  static {
    ModConfigSpec.Builder b = new ModConfigSpec.Builder();
    b.push("endVoid");
    DEADLY = b.comment("Create: Atmospherics carries players who fall into the End's void back up to where they last stood.",
        "True: nobody is carried back, and a worn glider no longer opens by itself over the void, so the void stays",
        "deadly. Opening the glider yourself, wind and updrafts stay as they are.",
        "A server's setting also counts for the players on it, from the next time they join.").define("staysDeadly", false);
    b.pop();
    SPEC = b.build();
  }

  private EndVoid() {}

  static void register(IEventBus modBus, ModContainer mod) {
    mod.registerConfig(ModConfig.Type.SERVER, SPEC);
    modBus.addListener(ModConfigEvent.Loading.class, event -> { if (event.getConfig().getSpec() == SPEC) known = true; });
    modBus.addListener(ModConfigEvent.Reloading.class, event -> { if (event.getConfig().getSpec() == SPEC) known = true; });
  }

  /** The player leaves a world or server: its setting does not count for the next one. */
  static void forget() {
    known = false;
  }

  /** False as long as no server setting is known (a server without this mod, or an older version of it). */
  public static boolean staysDeadly() {
    return known && SPEC.isLoaded() && DEADLY.get();
  }
}
