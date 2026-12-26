package gg.compat.weather2fix.ships;

import net.neoforged.neoforge.common.ModConfigSpec;

/** The mod's only settings, in config/gg_compat_fixes-common.toml. The file only exists where Sable and SSRD are installed. */
public final class FarShipsSettings {
  static final ModConfigSpec.BooleanValue ON;
  static final ModConfigSpec.IntValue MAX_CHUNKS;
  static final ModConfigSpec.IntValue MAX_LOADED;
  private static final ModConfigSpec.IntValue SMALL_PARTS;
  public static final ModConfigSpec SPEC;

  static {
    ModConfigSpec.Builder b = new ModConfigSpec.Builder();
    b.comment("Sable ships stay visible from far away for players who have SSRD (Separate Sable Render Distance).").push("farShips");
    ON = b.comment("Server and singleplayer: keep ships loaded while a player can see them from afar. A ship with nobody near it is",
        "paused: it holds its place and nothing on it runs. False: Sable stores ships as soon as the land under them unloads.",
        "Operators can also change this with /farships on and /farships off.").define("enabled", true);
    MAX_CHUNKS = b.comment("Server and singleplayer: the farthest distance, in chunks, whatever a player's own SSRD distance is.",
        "Every ship within this distance stays loaded, together with the land under it.")
        .defineInRange("maxDistanceChunks", 128, 8, 256);
    MAX_LOADED = b.comment("Server and singleplayer: about this many chunks per dimension are kept loaded for far ships, the nearest ships first.",
        "Ships that are already loaded stay loaded before others are fetched from storage.",
        "Lower it if the server runs short of memory.")
        .defineInRange("maxLoadedChunks", 2000, 100, 20000);
    SMALL_PARTS = b.comment("Your own game: on ships farther away than this many blocks, small animated blocks (cogs, shafts, chests, beds)",
        "are not drawn. The hull, sails, wheels and propellers stay. A higher number costs a lot of frame rate.")
        .defineInRange("smallPartsDistance", 160, 64, 2048);
    b.pop();
    SPEC = b.build();
  }

  private FarShipsSettings() {}

  /** Blocks; for the drawing of far ships. */
  public static int smallPartsDistance() {
    return SMALL_PARTS.get();
  }
}
