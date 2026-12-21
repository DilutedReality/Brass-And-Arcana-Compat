package gg.compat.weather2fix.keys;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

import java.util.Map;

/**
 * "The thing in your hand owns its keys."
 *
 * Many mods put an action on the same key: R reloads a gun and is also ParCool's dodge, G switches the fire mode and
 * also opens the Curios screen. The game sends a key press to every action on that key, so both happen.
 *
 * While the player holds an item of one of the mods below, a key that has an action of that mod is given to that
 * mod's actions only. Vanilla actions always stay. With nothing of these mods in hand every key works as before, and
 * a key that the held mod does not use is never touched.
 *
 * Works on actions that read their key through the normal key state (isDown / consumeClick). A mod that compares raw
 * key codes itself is not affected.
 */
public final class HeldItemKeys {
  private static final String[] GUNS = {"key.tacz.", "key.taczaddon.", "key.lrtactical.", "key.tacz_tactical_breaching.", "key.createrenxin.", "tacztweaks.key."};
  /** Namespace of the held item -> name prefixes of the key actions that belong to it. */
  private static final Map<String, String[]> OWNERS = Map.of(
      "tacz", GUNS,
      "lrtactical", GUNS,
      "tacz_tactical_breaching", GUNS,
      "mekanism", new String[] {"key.mekanism."},
      "mekanismtools", new String[] {"key.mekanism."},
      "projecte", new String[] {"key.projecte."},
      "create_radar", new String[] {"create_radar.key."});

  private HeldItemKeys() {}

  /** Called right after the game has handed a key press to every action on that key. */
  public static void afterPress(InputConstants.Key key, boolean click) {
    Minecraft mc = Minecraft.getInstance();
    if (mc.player == null || mc.screen != null || mc.options == null) return;
    ItemStack held = mc.player.getMainHandItem();
    if (held.isEmpty()) return;
    String[] owners = OWNERS.get(BuiltInRegistries.ITEM.getKey(held.getItem()).getNamespace());
    if (owners == null) return;
    KeyMapping[] all = mc.options.keyMappings;
    boolean ownerOnKey = false;
    for (KeyMapping km : all) {
      if (owned(km, owners) && km.isActiveAndMatches(key)) { ownerOnKey = true; break; }
    }
    if (!ownerOnKey) return;
    for (KeyMapping km : all) {
      if (owned(km, owners) || km.getCategory().startsWith("key.categories.") || !km.isActiveAndMatches(key)) continue;
      if (click) km.consumeClick(); else km.setDown(false);
    }
  }

  private static boolean owned(KeyMapping km, String[] owners) {
    String name = km.getName();
    for (String prefix : owners) if (name.startsWith(prefix)) return true;
    return false;
  }
}
