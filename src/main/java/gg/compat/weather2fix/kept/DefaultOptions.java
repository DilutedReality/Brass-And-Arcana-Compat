package gg.compat.weather2fix.kept;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The pack's own options.txt lines (config/gg_compat_fixes/default-options.txt, for example the resource packs that
 * should be on). A game without an options.txt starts with them. In a game that has one, a new pack version only
 * changes what the player had left as the old version set it. So a pack needs no options.txt of its own, which every
 * update would put over the player's keys, video and sound settings.
 */
final class DefaultOptions {
  static final String FILE = "gg_compat_fixes/default-options.txt";

  /** Minecraft 1.21.1's own number for the format of options.txt. */
  private static final String VERSION = "version:3955";
  private static final String[] PACK_LISTS = {"resourcePacks", "incompatibleResourcePacks"};

  private DefaultOptions() {}

  /**
   * The pack's lines as a new options.txt. Without a version line Minecraft takes a file for one from before 2013: a
   * list of resource packs is fine with that, but one key line makes it drop the whole file.
   */
  static String starting(String defaults) {
    Map<String, String> l = lines(defaults);
    if (l.containsKey("version") || l.keySet().stream().noneMatch(k -> k.startsWith("key_"))) return defaults;
    return VERSION + (defaults.contains("\r\n") ? "\r\n" : "\n") + defaults;
  }

  /**
   * An options.txt that a launcher made (the CurseForge app can write a few of its own lines) has no list of resource
   * packs: the pack's goes in. Minecraft always writes that list, so a file the game has saved stays as it is.
   */
  static String addPacks(String options, String defaults) {
    if (lines(options).containsKey(PACK_LISTS[0])) return options;
    Map<String, String> pack = lines(defaults);
    if (!pack.containsKey(PACK_LISTS[0])) return options;
    String eol = options.contains("\r\n") ? "\r\n" : "\n";
    StringBuilder out = new StringBuilder(options);
    if (!options.isEmpty() && !options.endsWith("\n")) out.append(eol);
    for (String key : PACK_LISTS) if (pack.containsKey(key) && !lines(options).containsKey(key)) out.append(key).append(':').append(pack.get(key)).append(eol);
    return out.toString();
  }

  /** The player's options.txt after a pack update. oldDefaults: the lines of the version before (null if it had none). */
  static String update(String options, String oldDefaults, String newDefaults) {
    if (oldDefaults == null || newDefaults == null || oldDefaults.equals(newDefaults)) return options;
    Map<String, String> was = lines(oldDefaults);
    Map<String, String> now = lines(newDefaults);
    String eol = options.contains("\r\n") ? "\r\n" : "\n";
    List<String> out = new ArrayList<>();
    boolean changed = false;
    for (String line : options.split("\r?\n", -1)) {
      int c = line.indexOf(':');
      String key = c > 0 ? line.substring(0, c) : null;
      if (key != null && was.containsKey(key) && now.containsKey(key) && !was.get(key).equals(now.get(key))) {
        String mine = line.substring(c + 1);
        String value = mine.equals(was.get(key)) ? now.get(key) : mine;
        if (value.equals(mine) && mine.startsWith("[")) {
          List<String> merged = mergeList(list(mine), list(was.get(key)), list(now.get(key)));
          if (merged != null) value = "[" + String.join(",", merged) + "]";
        }
        if (!value.equals(mine)) {
          line = key + ":" + value;
          changed = true;
        }
      }
      out.add(line);
    }
    return changed ? String.join(eol, out) : options;
  }

  private static Map<String, String> lines(String text) {
    Map<String, String> m = new LinkedHashMap<>();
    for (String line : text.split("\r?\n")) {
      int c = line.indexOf(':');
      if (c > 0 && !line.startsWith("#")) m.put(line.substring(0, c), line.substring(c + 1));
    }
    return m;
  }

  /** The entries of ["a","b"], quotes kept; null when it is something else. */
  static List<String> list(String raw) {
    String s = raw.trim();
    if (!s.startsWith("[") || !s.endsWith("]")) return null;
    List<String> out = new ArrayList<>();
    int i = 1;
    while (i < s.length() - 1) {
      char c = s.charAt(i);
      if (c == ',' || Character.isWhitespace(c)) { i++; continue; }
      if (c != '"') return null;
      int e = i + 1;
      while (e < s.length() - 1 && s.charAt(e) != '"') e += s.charAt(e) == '\\' ? 2 : 1;
      if (e >= s.length() - 1) return null;
      out.add(s.substring(i, e + 1));
      i = e + 1;
    }
    return out;
  }

  /**
   * The player's list with the pack's change from "was" to "now": entries the pack dropped go, new ones come in at
   * the pack's place. A new entry that is only another version of a dropped one ("Zombies v0.13.zip" -> "v0.14.zip")
   * takes its place, and stays off if the player had switched the old one off.
   */
  static List<String> mergeList(List<String> mine, List<String> was, List<String> now) {
    if (mine == null || was == null || now == null) return null;
    List<String> out = new ArrayList<>(mine);
    List<String> dropped = new ArrayList<>(was);
    dropped.removeAll(now);
    for (int i = 0; i < now.size(); i++) {
      String add = now.get(i);
      if (was.contains(add) || out.contains(add)) continue;
      String old = null;
      for (String d : dropped) if (stem(d).equals(stem(add))) { old = d; break; }
      if (old != null) {
        dropped.remove(old);
        int at = out.indexOf(old);
        if (at >= 0) out.set(at, add);
        continue;
      }
      int at = out.size();
      for (int j = i - 1; j >= 0; j--) {
        int k = out.indexOf(now.get(j));
        if (k >= 0) { at = k + 1; break; }
      }
      out.add(at, add);
    }
    out.removeAll(dropped);
    return out;
  }

  /** The name without its version: letters only, lower case, colour codes and "v" before numbers dropped. */
  private static String stem(String name) {
    return name.toLowerCase(Locale.ROOT).replaceAll("§.", "").replaceAll("v?\\d+", "").replaceAll("[^\\p{L}:/]", "");
  }
}
