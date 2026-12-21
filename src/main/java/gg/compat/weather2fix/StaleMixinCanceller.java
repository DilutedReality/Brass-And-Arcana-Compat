package gg.compat.weather2fix;

import com.bawnorton.mixinsquared.api.MixinCanceller;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Switches off single mixins of other mods that were written for another version of the mod they patch and that stop
 * the game from starting with the version in the pack. Only the named mixin is skipped; the rest of that add-on keeps
 * working. Each entry is checked against the installed files, so it stops applying by itself once either side is
 * updated.
 *
 * Read by MixinSquared (bundled by several mods in both packs) through META-INF/services. Without MixinSquared this
 * class is never loaded and nothing changes.
 */
public final class StaleMixinCanceller implements MixinCanceller {
  /**
   * Per entry: the mixin class; the class file it patches; a test on that file; the mixin's own class file; a test on
   * that file. A test is text the file must contain, or "!" and text the file must not contain; a file that cannot be
   * read fails its test. The mixin is skipped only when both tests pass.
   */
  private static final String[][] STALE = {
    // TACZ-addon 1.2.0 hooks InteractKey.interactBlock(hit, player, game). TaCZ 1.2.0-hotfix added a fourth argument,
    // so the hook no longer fits and the whole add-on fails to load. Lost with the hook: its extra handling of the
    // interact key on a Gun Smith Table.
    {"com.mafuyu404.taczaddon.mixin.InteractGunSmithTable",
        "com/tacz/guns/client/input/InteractKey.class",
        "(Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/client/Minecraft;Z)V",
        "com/mafuyu404/taczaddon/mixin/InteractGunSmithTable.class",
        "!Lnet/minecraft/client/Minecraft;ZLorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V"},
    // Fracture Point 3.0.0-PT2 adds the ammo in its chestplate bundle to the gun HUD's ammo count by hooking
    // GunHudOverlay.handleInventoryAmmo. TaCZ 1.2.0-hotfix has no such method (it counts in handleCacheCount), and
    // the hook is required, so the game stops while starting. Lost with the hook: the HUD count leaves out the
    // bundle's ammo. Reloading from the bundle is done by its other mixins, which fit this TaCZ.
    {"com.raiiiden.warborn.mixin.client.GunHudOverlayMixin",
        "com/tacz/guns/client/gui/overlay/GunHudOverlay.class",
        "!handleInventoryAmmo",
        "com/raiiiden/warborn/mixin/client/GunHudOverlayMixin.class",
        "handleInventoryAmmo"},
    // Fracture Point 3.0.0-PT2 also lists its own recipe categories first in JEI by wrapping
    // RecipeCategorySortingConfig.getComparator(Collection) in RecipeManagerInternal's constructor. JEI 19.70 takes no
    // argument there, the hook is required, and JEI then fails to start (no recipes at all). Lost with the hook: the
    // order of the categories.
    {"com.raiiiden.warborn.mixin.jei.RecipeCategoryOrderMixin",
        "mezz/jei/library/config/RecipeCategorySortingConfig.class",
        "!(Ljava/util/Collection;)Ljava/util/Comparator;",
        "com/raiiiden/warborn/mixin/jei/RecipeCategoryOrderMixin.class",
        "Lmezz/jei/library/config/RecipeCategorySortingConfig;getComparator(Ljava/util/Collection;)Ljava/util/Comparator;"},
  };

  @Override
  public boolean shouldCancel(List<String> targetClassNames, String mixinClassName) {
    for (String[] s : STALE) {
      if (!s[0].equals(mixinClassName)) continue;
      boolean stale = passes(s[1], s[2]) && passes(s[3], s[4]);
      if (stale) System.out.println("[gg_compat_fixes] skipping " + mixinClassName + ": written for another version of the class it patches");
      return stale;
    }
    return false;
  }

  private static boolean passes(String classFile, String test) {
    String text = read(classFile);
    if (text == null) return false;
    return test.startsWith("!") ? !text.contains(test.substring(1)) : text.contains(test);
  }

  private static String read(String classFile) {
    try (InputStream in = StaleMixinCanceller.class.getClassLoader().getResourceAsStream(classFile)) {
      if (in != null) return new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
    } catch (Exception ignored) {}
    // Some mixin configs are prepared before the game's class loader can see the mods (Fracture Point's JEI config
    // is): read the class straight from the mod files then.
    try {
      for (var mf : net.neoforged.fml.loading.LoadingModList.get().getModFiles()) {
        java.nio.file.Path p = mf.getFile().findResource(classFile.split("/"));
        if (java.nio.file.Files.exists(p)) return new String(java.nio.file.Files.readAllBytes(p), StandardCharsets.ISO_8859_1);
      }
    } catch (Throwable ignored) {}
    System.out.println("[gg_compat_fixes] could not read " + classFile + " to check a mixin against it");
    return null;
  }
}
