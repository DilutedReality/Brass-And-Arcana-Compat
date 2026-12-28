package gg.compat.weather2fix;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Applies each patch for another mod only when that mod is installed, so a game or server without it logs no
 * "target was not found" or "Error loading class" warning. Patches of the game itself always apply.
 * Used by every gg_compat_*.mixins.json ("plugin").
 */
public final class MixinGate implements IMixinConfigPlugin {
  /** Mixin class name (without package) -> the mod it patches. "a+b" needs both; "!c" means not when c is installed. */
  private static final Map<String, String> NEEDS = Map.ofEntries(
      Map.entry("ChunkyAccessorMixin", "distanthorizons"),
      Map.entry("DhPortalShaderFlickerMixin", "distanthorizons"),
      Map.entry("TideClockBlockMixin", "sablewaves"),
      Map.entry("AlmanacItemMixin", "sablewaves"),
      Map.entry("FetchSamplerLoadedOnlyMixin", "sablewaves"),
      Map.entry("SeaEffectsLoadedOnlyMixin", "sablewaves"),
      Map.entry("ShoreSamplerLoadedOnlyMixin", "sablewaves"),
      Map.entry("GraveXpDeathEventsMixin", "gravestone"),
      Map.entry("GraveXpBlockMixin", "gravestone"),
      Map.entry("GraveShipMixin", "gravestone+sable+!gravestone_sable_compat"),
      Map.entry("IrisVeilLevititeMixin", "irisveil"),
      Map.entry("HoseLinkWrenchServerFixMixin", "loconautics"),
      Map.entry("SableCollisionGuardMixin", "sable"),
      Map.entry("ShoulderSurfingShipPickMixin", "shouldersurfing"),
      Map.entry("SeaContactFishingMixin", "aeronauticswinds"),
      Map.entry("ItemEntityCatchHomingMixin", "aeronauticswinds"),
      Map.entry("AtmosDryPocketMixin", "aeronauticswinds"),
      Map.entry("AtmosSeaLevelLoadedOnlyMixin", "aeronauticswinds"),
      Map.entry("AtmosGreenhouseLoadedOnlyMixin", "aeronauticswinds"),
      Map.entry("AtmosPlayerAreaLoadedOnlyMixin", "aeronauticswinds"),
      Map.entry("AtmosSurfaceLoadedOnlyMixin", "aeronauticswinds"),
      Map.entry("AtmosBeachLoadedOnlyMixin", "aeronauticswinds"),
      Map.entry("AtmosCameraWaveFogMixin", "aeronauticswinds"),
      Map.entry("AtmosEndVoidMixin", "aeronauticswinds"),
      Map.entry("WatutParticleSmoothMixin", "watut"),
      Map.entry("GeckoLenientMolangMixin", "geckolib"),
      Map.entry("PncBeltWrenchMixin", "pneumaticcraft"),
      Map.entry("PncOilLakeLodMixin", "pneumaticcraft"),
      Map.entry("ArsRainbowLensMixin", "ars_elemental"),
      Map.entry("RenxinServerMixin", "createrenxin"),
      Map.entry("HoldingChunkMapAccess", "sable+ssrd"),
      Map.entry("HoldingChunkMapMixin", "sable+ssrd"),
      Map.entry("TicketManagerMixin", "sable+ssrd"),
      Map.entry("PhysicsSystemMixin", "sable+ssrd"),
      Map.entry("ServerSubLevelMixin", "sable+ssrd"),
      Map.entry("PausedLevelMixin", "sable+ssrd"),
      Map.entry("PausedChunkSourceMixin", "sable+ssrd"),
      Map.entry("ShipListMixin", "sable+ssrd"),
      Map.entry("FarBlockEntitiesMixin", "sable+ssrd"),
      Map.entry("SubmarineListMixin", "sable+ssrd+create_submarine"),
      Map.entry("WeatherBehindPairMixin", "weatherglass"),
      Map.entry("BreachingDistantShotMixin", "tacz_tactical_breaching"));

  private static boolean started;

  /** Runs before the game reads options.txt and before mods read their settings: the moment to put kept settings back. */
  @Override
  public void onLoad(String mixinPackage) {
    if (started) return; // one plugin object per mixin file
    started = true;
    try {
      if (net.neoforged.fml.loading.FMLLoader.getDist().isClient()) {
        gg.compat.weather2fix.kept.SettingsKeeper.onGameStart(
            net.neoforged.fml.loading.FMLPaths.GAMEDIR.get(), net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get());
      }
    } catch (Throwable t) {
      org.slf4j.LoggerFactory.getLogger("gg_compat_fixes").warn("Kept settings: not available: {}", t.toString());
    }
  }

  @Override
  public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
    String rule = NEEDS.get(mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1));
    if (rule == null) return true;
    for (String mod : rule.split("\\+")) {
      if (mod.startsWith("!")) {
        if (present(mod.substring(1))) return false;
      } else if (!installed(mod)) {
        return false;
      }
    }
    return true;
  }

  /** For "not when installed" rules: if the loader can't tell, the mod counts as absent. */
  private static boolean present(String modId) {
    try {
      return net.neoforged.fml.loading.FMLLoader.getLoadingModList().getModFileById(modId) != null;
    } catch (Throwable t) {
      return false;
    }
  }

  private static boolean installed(String modId) {
    try {
      return net.neoforged.fml.loading.FMLLoader.getLoadingModList().getModFileById(modId) != null;
    } catch (Throwable t) {
      return true; // can't tell: let Mixin decide as before
    }
  }

  @Override public String getRefMapperConfig() { return null; }
  @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
  @Override public List<String> getMixins() { return null; }
  @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
  @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
