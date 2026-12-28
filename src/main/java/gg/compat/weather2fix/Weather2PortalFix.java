package gg.compat.weather2fix;

import gg.compat.weather2fix.ships.FarShips;
import gg.compat.weather2fix.ships.FarShipsPayload;
import gg.compat.weather2fix.ships.FarShipsSettings;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Brass &amp; Arcana: Compat Fixes. Almost all of the work happens in the mixins under
 * {@code gg.compat.weather2fix.mixin}; this class only starts the client-side watcher for Create's moving parts on
 * ships (FlywheelWatch) and, next to Sable and SSRD, far ships with their settings and command (ships.FarShips),
 * and registers the End void setting (EndVoid). The player's own settings files are looked after by
 * kept.SettingsKeeper, which MixinGate starts before the game reads them.
 * (The class keeps its first name so that older notes and logs still point at it.)
 */
@Mod(Weather2PortalFix.MOD_ID)
public class Weather2PortalFix {
  public static final String MOD_ID = "gg_compat_fixes";

  public Weather2PortalFix(IEventBus modBus, ModContainer mod) {
    if (ModList.get().isLoaded("sable") && ModList.get().isLoaded("ssrd")) {
      mod.registerConfig(ModConfig.Type.COMMON, FarShipsSettings.SPEC);
      // optional: a player without this mod (or a server without it) still connects normally
      modBus.addListener(RegisterPayloadHandlersEvent.class, event -> event.registrar("1").optional()
          .playToServer(FarShipsPayload.TYPE, FarShipsPayload.CODEC, (payload, ctx) -> {}));
      NeoForge.EVENT_BUS.addListener(FarShips::onLevelTick);
      NeoForge.EVENT_BUS.addListener(FarShips::onLevelUnload);
      NeoForge.EVENT_BUS.addListener(FarShips::registerCommand);
      NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, FarShips::onServerStopping);
      NeoForge.EVENT_BUS.addListener(FarShips::onServerStopped);
    }
    if (ModList.get().isLoaded("aeronauticswinds")) EndVoid.register(modBus, mod);
    if (FMLEnvironment.dist.isClient()) {
      NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut.class, event -> EndVoid.forget());
      NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.GameShuttingDownEvent.class,
          event -> gg.compat.weather2fix.kept.SettingsKeeper.onGameStop());
      gg.compat.weather2fix.addons.FlywheelWatch.init();
      WeatherGlassDepth.init();
    }
  }
}
