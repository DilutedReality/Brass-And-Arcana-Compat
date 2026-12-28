package gg.compat.weather2fix.kept;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Carries a player's own settings over a modpack update. An update made by a launcher puts the pack's new config
 * folder in place of the old one, and with it every personal setting is gone (video and shader choice, minimap, camera,
 * JEI bookmarks and so on).
 *
 * <p>In the player's game only. The folder "kept-settings" next to config holds two copies of the personal settings
 * files: "pack" as the pack brought them and "yours" as they were when the game last started or closed. A small file in
 * config carries this install's number; when it is missing or has another number, the pack was updated. Then
 * the player's own files go back with everything in them that the new pack changed; where that is not safe, the values
 * the player had changed are put into the new files one by one. The values that Auto Settings Adjuster
 * wrote are left to that mod. The files as they were before stay in "before-update", and "last-update.txt" lists what
 * was carried over. A file named off.txt in kept-settings switches all of this off.
 *
 * <p>Works on plain files and knows nothing of the game, so it can run before any mod reads its settings.
 */
public final class SettingsKeeper {
  static final Logger LOG = LoggerFactory.getLogger("gg_compat_fixes");
  static final String FOLDER = "kept-settings";
  static final String MARKER = "gg_compat_fixes-kept-settings.txt";
  /**
   * This install's number once more, in a file that no pack brings. The marker above may come with a pack, over the one
   * that was here; this file is then still there if the update left the other files of the old config folder in place.
   */
  static final String HERE = "gg_compat_fixes/this-install.txt";
  /** Marks inside a kept copy: every file of a new pack is there; the player's settings went in. */
  private static final String COMPLETE = ".complete";
  private static final String CARRIED = ".carried";
  /** In a copy of the pack's files: names those that may be the player's, made by a mod or changed before the copy. */
  private static final String PERHAPS = ".perhaps-yours";
  /** In the folder itself: the pack brought HERE along (by mistake), so that file tells nothing in this game. */
  private static final String PACK_HAS_HERE = ".pack-has-this-install";
  private static final long MAX_BYTES = 512 * 1024;
  private static final int MAX_FILES = 600;

  /** Personal settings files, as paths below the game folder. Case does not matter. */
  private static final Pattern PERSONAL = Pattern.compile(String.join("|",
      // any mod's own client settings
      "config/(.+/)?[^/]+-client\\.(toml|json5?|properties|cfg)",
      "config/(bettercombat/client\\.json5|tide/tide_client\\.json)",
      // picture and sound
      "config/(sodium-options\\.json|iris\\.properties|distanthorizons\\.toml|moreculling\\.toml|entityculling\\.json"
          + "|entity_model_features\\.json|entity_texture_features\\.json|dynamic_fps\\.json|lambdynlights\\.toml"
          + "|weatherglass\\.properties|visuality/config\\.toml|ambimod\\.json|ambimod/ambicore\\.json"
          + "|parcool-animation\\.toml|particle_core_config\\.toml|euphoria_patcher/settings\\.toml"
          + "|sound_physics_remastered/soundphysics\\.properties|ssrd-[a-z]+\\.toml)",
      "shaderpacks/[^/]+\\.txt",
      // map, item list, tooltips, mouse and keys
      "config/xaerohud\\.txt",
      "config/xaero/(lib|minimap|world-map)/(client\\.cfg|profiles/.+)",
      "config/jei/(client/.+\\.ini|blacklist\\.json|world/.+)",
      "config/mezz_config/client/.+\\.ini",
      "config/jade/[^/]+\\.json",
      "config/(mousetweaks\\.cfg|fzzy_config/keybinds\\.toml|gg_compat_fixes-keybinds\\.txt)",
      // this mod's own settings
      "config/gg_compat_fixes-(common|server)\\.toml"), Pattern.CASE_INSENSITIVE);
  /** Files a pack brings and a player does not edit: only the pack's copy is kept, to compare the next version with. */
  private static final String DEFAULTS = "config/" + DefaultOptions.FILE;
  private static final String AUTO_RECORDS = "config/auto_settings_adjuster/pack-values.txt";

  private final Path game;
  private final Path config;
  private final Path home;
  private final List<String> report = new ArrayList<>();
  private int carried;
  private int files;
  /** Files in the "pack" copy that may be the player's own (see PERHAPS). */
  private Set<String> perhapsYours = Set.of();
  /** The settings are in the new files; whatever still goes wrong after this must not put them in a second time. */
  private boolean carriedOver;

  private static SettingsKeeper running;
  private static boolean hooked;

  SettingsKeeper(Path game, Path config) {
    this.game = game;
    this.config = config;
    this.home = game.resolve(FOLDER);
  }

  /** At the very start of the game, before mods read their settings. */
  public static void onGameStart(Path game, Path config) {
    SettingsKeeper k = new SettingsKeeper(game, config);
    try {
      // a config folder outside the game folder: nothing here would find it again
      if (!config.toAbsolutePath().normalize().equals(game.resolve("config").toAbsolutePath().normalize())) return;
      k.start();
      running = k;
      // a crash closes the game without the event that onGameStop waits for
      if (!hooked) Runtime.getRuntime().addShutdownHook(new Thread(SettingsKeeper::onGameStop, "gg_compat_fixes kept settings"));
      hooked = true;
    } catch (Throwable t) {
      LOG.warn("Kept settings: could not look after the settings files: {}", t.toString());
      // an update that did not get as far as the player's settings is tried again next time, from the same copies
      if (k.carriedOver) running = k;
    }
  }

  /** When the game closes. */
  public static synchronized void onGameStop() {
    SettingsKeeper k = running;
    if (k == null) return;
    try {
      // a pack update while the game was running: these are not the player's files any more
      String id = readSmall(k.home.resolve("id.txt"));
      if (!k.off() && id != null && id.equals(k.marker())) k.copy(k.found(), "yours", false);
    } catch (Throwable t) {
      LOG.warn("Kept settings: could not copy the settings files: {}", t.toString());
    }
  }

  private boolean off() {
    return Files.exists(home.resolve("off.txt"));
  }

  void start() throws IOException {
    if (off()) {
      // A new config folder came while this is off: switched on again, it is a first start, as the copies here are
      // from before and must not go in. Without one, switching on again simply goes on where it stopped.
      String last = readSmall(home.resolve("id.txt"));
      if (last != null && !last.equals(marker())) {
        Files.deleteIfExists(home.resolve("id.txt"));
        for (String copy : new String[]{"pack-new", "pack"}) Files.deleteIfExists(home.resolve(copy).resolve(COMPLETE));
      }
      return;
    }
    String id = readSmall(home.resolve("id.txt"));
    // the last update's settings went in, but its copies were not put away: the number below says what came after
    if (Files.exists(home.resolve("pack-new").resolve(CARRIED))) takePack();
    boolean interrupted = Files.exists(home.resolve("pack-new").resolve(COMPLETE));
    perhapsYours = names(home.resolve("pack").resolve(PERHAPS));
    if (id == null && !interrupted) {
      // First start with this mod: what is there now counts as the pack's own. In a game that has been played, or without
      // a marker from the pack, files of the player's own may well be among them.
      startingOptions();
      if (number(HERE) != null) write(home.resolve(PACK_HAS_HERE), "");
      Map<String, Path> now = found();
      copy(now, "pack", false);
      perhapsYours("pack", marker() == null || played() ? now.keySet() : Set.of());
      copy(now, "yours", false);
      writeReadme();
      newId();
      return;
    }
    if (interrupted && id != null && id.equals(marker())) {
      // the game was closed right after the last update was carried over: only the last steps are missing
      putAway();
      return;
    }
    if (!interrupted && id != null && id.equals(marker())) {
      startingOptions();
      copy(found(), "yours", false);
      if (!id.equals(number(HERE))) write(config.resolve(HERE), HERE_TEXT + id + "\n");
      return;
    }
    if (!interrupted && marker() != null && marker().equals(number(HERE)) && !Files.exists(home.resolve(PACK_HAS_HERE))) {
      // Both numbers are of another install or an earlier day: no update does that. The player put a config folder
      // here by hand (a backup, or the one of their old install), so all of it stays, and counts as theirs.
      replaceFolder("before-update", "yours");
      startingOptions();
      copy(found(), "yours", false);
      say("The config folder is one you put here yourself, so it stays as it is.");
      newId();
      return;
    }
    update(interrupted);
  }

  /** Has this game been started before today's first start with this mod? The log of an earlier start is packed away by now. */
  private boolean played() {
    for (String top : new String[]{"logs", "saves"}) {
      Path dir = game.resolve(top);
      if (!Files.isDirectory(dir)) continue;
      try (var list = Files.newDirectoryStream(dir, p -> top.equals("saves") ? Files.isDirectory(p) : p.toString().endsWith(".gz"))) {
        if (list.iterator().hasNext()) return true;
      } catch (IOException | RuntimeException e) {
        LOG.debug("Kept settings: {} not read: {}", top, e.toString());
      }
    }
    return false;
  }

  /** The last steps of an update. This install has its new number by now, so nothing is ever carried over twice. */
  private void putAway() throws IOException {
    replaceFolder("before-update", "yours");
    takePack();
    writeReadme();
    copy(found(), "yours", false);
  }

  private void takePack() throws IOException {
    replaceFolder("pack", "pack-new");
    for (String mark : new String[]{CARRIED, COMPLETE}) Files.deleteIfExists(home.resolve("pack").resolve(mark));
  }

  /**
   * Some launchers put an update's files over the old ones and leave the rest of the folder alone. Then files that a mod
   * made for the player are still there, among the pack's: these must not count as the pack's at the update after it.
   */
  private Set<String> stillYours(Map<String, Path> now, Map<String, Path> pack) throws IOException {
    Set<String> out = new TreeSet<>();
    String here = number(HERE);
    if (here == null || !here.equals(readSmall(home.resolve("id.txt")))) return out; // a new folder: all of it is the pack's
    for (Map.Entry<String, Path> y : below("yours").entrySet()) {
      String f = y.getKey();
      if (now.containsKey(f) && (!pack.containsKey(f) || perhapsYours.contains(f) && Files.mismatch(now.get(f), y.getValue()) < 0)) out.add(f);
    }
    return out;
  }

  // ------------------------------------------------------------------ a new config folder

  private void update(boolean interrupted) throws IOException {
    Map<String, Path> now = found();
    Map<String, Path> pack = below("pack");
    // a marker that the pack itself ships is proof of an update; without one, look for any file the pack had
    boolean anyOfThePack = pack.isEmpty() || marker() != null;
    for (String f : pack.keySet()) if (f.startsWith("config/") && now.containsKey(f)) anyOfThePack = true;
    if (!anyOfThePack && !interrupted) {
      // someone emptied the config folder to start over: respect that
      replaceFolder("before-update", "yours");
      startingOptions();
      now = found();
      copy(now, "pack", false);
      perhapsYours("pack", now.keySet());
      copy(now, "yours", false);
      say("The config folder was empty at this start, so nothing was carried over.");
      newId();
      LOG.info("Kept settings: the config folder was emptied, so nothing was carried over (your old files are in {}/before-update)", FOLDER);
      return;
    }
    if (!interrupted) {
      // the new pack's files, untouched; the mark says that this copy is whole, in case the game is closed half-way
      copy(now, "pack-new", true);
      perhapsYours("pack-new", stillYours(now, pack));
      Files.writeString(home.resolve("pack-new").resolve(COMPLETE), "");
    }
    Map<String, Path> yours = below("yours");
    Map<String, Path> fresh = below("pack-new");
    AutoValues auto = AutoValues.read(home.resolve("yours").resolve(AUTO_RECORDS));
    for (Map.Entry<String, Path> e : yours.entrySet()) {
      String f = e.getKey();
      if (!PERSONAL.matcher(f).matches()) continue;
      try {
        carry(f, e.getValue(), pack.get(f), fresh.get(f), auto);
      } catch (IOException | RuntimeException x) {
        report.add(f + ": left as the pack has it (" + x + ")");
      }
    }
    try {
      options(pack.get(DEFAULTS), fresh.get(DEFAULTS));
      startingOptions();
    } catch (IOException | RuntimeException x) {
      report.add("options.txt: left as it is (" + x + ")");
    }
    say("The modpack was updated. " + carried + " of your own settings were carried over, in " + files + " files.");
    newId();
    Files.writeString(home.resolve("pack-new").resolve(CARRIED), "");
    carriedOver = true;
    putAway();
    LOG.info("Kept settings: the modpack was updated; carried over {} of your own settings in {} files (see {}/last-update.txt)", carried, files, FOLDER);
  }

  private void say(String what) {
    List<String> out = new ArrayList<>();
    out.add(what);
    out.add("Your files as they were before: " + FOLDER + "/before-update");
    out.add("");
    out.addAll(report);
    Path to = home.resolve("last-update.txt");
    try {
      writable(to);
      write(to, String.join(System.lineSeparator(), out) + System.lineSeparator());
    } catch (IOException x) {
      LOG.warn("Kept settings: last-update.txt could not be written: {}", x.toString());
    }
  }

  /** One personal file: yours, the old pack's (null if it had none) and the new pack's (null if it has none). */
  private void carry(String f, Path yoursFile, Path oldFile, Path newFile, AutoValues auto) throws IOException {
    String yours = text(yoursFile);
    String old = oldFile == null ? null : text(oldFile);
    Path target = game.resolve(f);
    if (yours == null) return;
    if (newFile == null) {
      // The new pack has no such file. One the old pack brought is history, one a mod made for the player goes back
      // whole, and so does one that may be either.
      if (Files.exists(target)) return;
      if (old != null && !perhapsYours.contains(f)) {
        if (!yours.equals(old)) report.add(f + ": no longer in the pack, not put back");
        return;
      }
      List<String> notes = new ArrayList<>();
      String whole = whole(f, yours, auto, notes);
      if (whole != null) {
        write(target, whole);
        done(f, 1, "your file");
      }
      report.addAll(notes);
      return;
    }
    if (yours.equals(old)) return;
    String fresh = text(newFile);
    if (fresh == null || fresh.equals(yours)) return;
    if (old == null) {
      report.add(f + ": new in the pack, left as the pack has it");
      return;
    }
    ConfigText y = ConfigText.parse(f, yours);
    ConfigText o = ConfigText.parse(f, old);
    ConfigText n = ConfigText.parse(f, fresh);
    boolean shaderOptions = f.toLowerCase(Locale.ROOT).startsWith("shaderpacks/");
    if (damaged(yours, y, shaderOptions, n)) {
      report.add(f + ": your file was empty or damaged, left as the pack has it");
      return;
    }
    if (y == null || o == null || n == null || !y.structured() || !o.structured() || !n.structured()) {
      if (fresh.equals(old)) {
        write(target, yours);
        done(f, 1, "your file");
      } else {
        report.add(f + ": changed by the pack too, left as the pack has it");
      }
      return;
    }
    if (!shaderOptions && ontoYours(f, target, fresh.equals(old), y, o, n, auto)) return;
    if (!y.hiddenText().equals(o.hiddenText()) && !y.hiddenText().equals(n.hiddenText())) {
      report.add(f + ": you changed a part that can't be carried over by itself, it is as the pack has it (yours: see before-update)");
    }
    Map<String, String> put = new LinkedHashMap<>();
    Map<String, String> add = new LinkedHashMap<>();
    Set<String> remove = new LinkedHashSet<>();
    List<String> dropped = new ArrayList<>();
    for (String key : y.keys()) {
      String mine = y.raw(key);
      String was = o.raw(key);
      String is = n.raw(key);
      if (mine.equals(was) || mine.equals(is) || aboutVersions(key)) continue;
      // written by Auto, unless it is also this game's own value: then the player set it and Auto kept to it
      if (auto.wrote(f, key, y.value(key)) && !auto.isOwn(f, key, y.value(key))) continue;
      if (is == null) {
        // shader option files list only what differs from the shader's own defaults
        if (shaderOptions) add.put(key, mine);
        else dropped.add(key + " = " + mine + "  (not in the pack's new file)");
        continue;
      }
      if (was == null && !shaderOptions) {
        // can't tell whether the player or the mod wrote it
        dropped.add(key + " = " + mine + "  (new in the pack's file, now " + is + ")");
        continue;
      }
      String fits = is.equals(was) ? mine : fit(mine, is, y.kind);
      if (fits == null) {
        report.add(f + ": " + key + " = " + mine + " no longer fits, left at " + is);
        continue;
      }
      put.put(key, fits);
    }
    if (shaderOptions) {
      for (String key : o.keys()) if (y.raw(key) == null && o.raw(key).equals(n.raw(key)) && !aboutVersions(key)) remove.add(key);
    }
    if (put.isEmpty() && add.isEmpty() && remove.isEmpty()) {
      left(f, dropped);
      return;
    }
    String out = n.with(put);
    if (!remove.isEmpty()) out = ConfigText.parse(f, out).withoutLines(remove);
    if (!add.isEmpty()) {
      String eol = out.contains("\r\n") ? "\r\n" : "\n";
      StringBuilder sb = new StringBuilder(out);
      if (!out.isEmpty() && !out.endsWith("\n")) sb.append(eol);
      add.forEach((k, v) -> sb.append(k).append('=').append(v).append(eol));
      out = sb.toString();
    }
    write(target, out);
    done(f, put.size() + add.size() + remove.size(), null);
    put.forEach((k, v) -> report.add("    " + k + " = " + v + "  (pack: " + n.raw(k) + ")"));
    add.forEach((k, v) -> report.add("    " + k + " = " + v));
    remove.forEach(k -> report.add("    " + k + " back to the shader's own value"));
    left(f, dropped);
  }

  /**
   * Did a crash or a power cut leave the player's file empty, cut off or full of zeros? An update must be able to
   * repair that. An empty shader option file is none: everything in it is at the shader's own value.
   */
  private static boolean damaged(String yours, ConfigText y, boolean shaderOptions, ConfigText fresh) {
    if (yours.indexOf('\0') >= 0) return true;
    if (fresh == null || fresh.keys().isEmpty() || !fresh.structured()) return false; // nothing to compare with
    return y == null || yours.isBlank() && !shaderOptions;
  }

  /**
   * The usual way: the player's own file with what the new pack changed in it. So settings that the pack's file does
   * not list stay as well; many packs ship short files, and the mod writes the rest into them at the first start.
   * False, with nothing done, where that is not safe: the pack's file has another version number or settings that the
   * player's file doesn't have yet, or parts that can't be compared. Then single values go into the pack's file.
   */
  private boolean ontoYours(String f, Path target, boolean sameInPack, ConfigText y, ConfigText o, ConfigText n, AutoValues auto) throws IOException {
    if (!sameInPack) {
      if (y.hidden() || o.hidden() || n.hidden()) return false;
      for (String key : n.keys()) {
        if (!n.raw(key).equals(o.raw(key)) && (y.raw(key) == null || aboutVersions(key))) return false;
      }
    }
    Map<String, String> put = new LinkedHashMap<>();
    Set<String> gone = new LinkedHashSet<>();
    List<String> kept = new ArrayList<>();
    List<String> misfits = new ArrayList<>();
    List<String> dropped = new ArrayList<>();
    int unlisted = 0;
    for (String key : y.keys()) {
      String mine = y.raw(key);
      String was = o.raw(key);
      String is = n.raw(key);
      if (auto.wrote(f, key, y.value(key)) && !auto.isOwn(f, key, y.value(key))) {
        String own = auto.own(f, key);
        if (is != null) put.put(key, is);
        else if (own != null) put.put(key, quotedLike(mine, own));
        else gone.add(key); // nobody knows what was there before Auto: the mod writes its own value again
      } else if (is == null && was != null && !perhapsYours.contains(f)) { // (else the mod may have written it there, not the pack)
        gone.add(key);
        if (!mine.equals(was) && !aboutVersions(key)) dropped.add(key + " = " + mine + "  (not in the pack's new file)");
      } else if (is == null) {
        unlisted++;
      } else if (mine.equals(is) || aboutVersions(key)) {
        continue;
      } else if (was == null) {
        put.put(key, is); // can't tell whether the player or the mod wrote it
        dropped.add(key + " = " + mine + "  (new in the pack's file, now " + is + ")");
      } else if (mine.equals(was)) {
        put.put(key, is);
      } else {
        String fits = is.equals(was) ? mine : fit(mine, is, y.kind); // the pack still has the old value: yours fitted then
        put.put(key, fits == null ? is : fits);
        if (fits == null) misfits.add(f + ": " + key + " = " + mine + " no longer fits, left at " + is);
        else kept.add("    " + key + " = " + fits + "  (pack: " + is + ")");
      }
    }
    if (!gone.isEmpty() && y.kind == ConfigText.Kind.JSON) return false;
    boolean takenOut = false;
    for (String key : n.keys()) if (y.raw(key) == null) takenOut = true; // entries the player's file no longer has
    String out = y.with(put);
    if (!gone.isEmpty()) out = ConfigText.parse(f, out).withoutLines(gone);
    // the last one: a change in a part that is not compared value by value, in a list of tables for example
    if (!kept.isEmpty() || unlisted > 0 || takenOut || sameInPack && !ConfigText.essence(out, y.kind).equals(ConfigText.essence(n.text, y.kind))) {
      write(target, out);
      done(f, kept.size(), kept.isEmpty() ? "your file" : null);
      report.addAll(kept);
      if (unlisted > 0) report.add("    " + unlisted + " that the pack's file doesn't list stay as they were");
    }
    report.addAll(misfits);
    left(f, dropped);
    return true;
  }

  private static String quotedLike(String raw, String value) {
    return raw.startsWith("\"") || raw.startsWith("'") ? raw.charAt(0) + value + raw.charAt(0) : value;
  }

  private void left(String f, List<String> dropped) {
    if (dropped.isEmpty()) return;
    report.add(f + ": not carried over");
    for (String d : dropped.subList(0, Math.min(20, dropped.size()))) report.add("    " + d);
    if (dropped.size() > 20) report.add("    and " + (dropped.size() - 20) + " more, see before-update");
  }

  /** A file the pack does not have, ready to go back whole; null if it should not. */
  private String whole(String f, String yours, AutoValues auto, List<String> notes) {
    ConfigText y = ConfigText.parse(f, yours);
    if (yours.isBlank() || yours.indexOf('\0') >= 0) return null;
    if (y == null) return yours;
    Map<String, String> put = new LinkedHashMap<>();
    for (String key : y.keys()) {
      if (!auto.wrote(f, key, y.value(key))) continue;
      String own = auto.own(f, key);
      if (own == null) return null; // Auto wrote it and nobody knows what was there before
      put.put(key, quotedLike(y.raw(key), own));
    }
    String shader = f.equalsIgnoreCase("config/iris.properties") ? missingShader(yours) : null;
    if (shader != null) {
      put.put("shaderPack", "");
      notes.add("    your shader pack " + shader + " is no longer in the shaderpacks folder: pick one in the shader menu");
    }
    return put.isEmpty() ? yours : y.with(put);
  }

  /** The shader pack Iris was set to, if it is gone: the update may have brought another version of it under another name. */
  private String missingShader(String irisProperties) {
    try {
      Properties p = new Properties();
      p.load(new StringReader(irisProperties)); // names are escaped in there, letters like ü as well
      String shader = p.getProperty("shaderPack", "").trim();
      return shader.isEmpty() || Files.exists(game.resolve("shaderpacks").resolve(shader)) ? null : shader;
    } catch (IOException | RuntimeException e) {
      return null;
    }
  }

  /** Your value in the form the new file uses, or null if it is another sort of value now. */
  private static String fit(String mine, String is, ConfigText.Kind kind) {
    char a = ConfigText.sort(mine);
    char b = ConfigText.sort(is);
    if (a == b) return mine;
    if (kind == ConfigText.Kind.JSON && (mine.equals("null") || is.equals("null"))) return mine; // "not set" goes with every sort
    if (a == 'i' && b == 'd') return mine + ".0";
    // "key = " with nothing behind it, and words: plain files only
    if ((a == 'e' || a == 'w') && (b == 'e' || b == 'w')) return mine;
    return null;
  }

  /** Version stamps belong to the new files. */
  private static boolean aboutVersions(String key) {
    return key.substring(key.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT).contains("version");
  }

  private void done(String f, int count, String what) {
    files++;
    carried += count;
    report.add(f + ": " + (what != null ? what : count == 1 ? "1 setting" : count + " settings"));
  }

  // ------------------------------------------------------------------ options.txt

  /** A game without an options.txt starts with the pack's lines. */
  private void startingOptions() throws IOException {
    Path options = game.resolve("options.txt");
    Path defaults = config.resolve(DefaultOptions.FILE);
    if (!Files.isRegularFile(defaults)) return;
    String pack = text(defaults);
    if (pack == null) return;
    if (!Files.exists(options)) {
      write(options, DefaultOptions.starting(pack));
      LOG.info("Kept settings: no options.txt yet, so the game starts with the modpack's (config/{})", DefaultOptions.FILE);
      return;
    }
    String mine = text(options);
    String out = mine == null ? null : DefaultOptions.addPacks(mine, pack);
    if (out == null || out.equals(mine)) return;
    write(options, out);
    LOG.info("Kept settings: options.txt had no list of resource packs yet, so the modpack's is in (config/{})", DefaultOptions.FILE);
  }

  private void options(Path oldDefaults, Path newDefaults) throws IOException {
    Path options = game.resolve("options.txt");
    if (oldDefaults == null || newDefaults == null || !Files.isRegularFile(options)) return;
    String mine = text(options);
    if (mine == null) return;
    String out = DefaultOptions.update(mine, text(oldDefaults), text(newDefaults));
    if (out.equals(mine)) return;
    write(options, out);
    report.add("options.txt: the pack's new resource packs were added to your list");
  }

  // ------------------------------------------------------------------ files

  /** Every file worth a copy that is in the game folder now, by its path below it. */
  private Map<String, Path> found() throws IOException {
    Map<String, Path> out = new TreeMap<>();
    for (String top : new String[]{"config", "shaderpacks"}) {
      Path root = game.resolve(top);
      if (!Files.isDirectory(root)) continue;
      Files.walkFileTree(root, new SimpleFileVisitor<>() {
        @Override
        public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes a) {
          // unpacked shader packs hold thousands of files and none of the settings
          return top.equals("shaderpacks") && !dir.equals(root) ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult visitFile(Path file, BasicFileAttributes a) {
          if (!a.isRegularFile() || a.size() > MAX_BYTES || out.size() >= MAX_FILES) return FileVisitResult.CONTINUE;
          String rel = rel(game, file);
          if (rel.equals(DEFAULTS) || rel.equals(AUTO_RECORDS) || PERSONAL.matcher(rel).matches()) out.put(rel, file);
          return FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult visitFileFailed(Path file, IOException e) {
          return FileVisitResult.CONTINUE;
        }
      });
    }
    return out;
  }

  /** The files of one of the kept copies. */
  private Map<String, Path> below(String copy) throws IOException {
    Map<String, Path> out = new TreeMap<>();
    Path root = home.resolve(copy);
    if (!Files.isDirectory(root)) return out;
    try (var all = Files.walk(root)) {
      for (Path p : (Iterable<Path>) all::iterator) {
        if (Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) out.put(rel(root, p), p);
      }
    }
    out.keySet().removeAll(Set.of(COMPLETE, CARRIED, PERHAPS));
    return out;
  }

  /**
   * Makes a kept copy hold exactly these files; files that did not change are not written again.
   *
   * @param all without every single file the copy is no use: stop at the first one that can't be copied
   */
  private void copy(Map<String, Path> from, String copy, boolean all) throws IOException {
    Path root = home.resolve(copy);
    Files.createDirectories(root);
    for (Map.Entry<String, Path> old : below(copy).entrySet()) {
      if (!from.containsKey(old.getKey())) delete(old.getValue());
    }
    for (Map.Entry<String, Path> e : from.entrySet()) {
      Path to = root.resolve(e.getKey());
      try {
        if (Files.isRegularFile(to) && Files.mismatch(to, e.getValue()) < 0) continue;
        Files.createDirectories(to.getParent());
        writable(to);
        for (int tries = 1; ; tries++) {
          try {
            Files.copy(e.getValue(), to, StandardCopyOption.REPLACE_EXISTING);
            break;
          } catch (IOException x) {
            if (!all || tries == 10) throw x;
            Thread.sleep(100); // a virus scanner looks at new files, and holds them for a moment
          }
        }
        writable(to); // Windows copies "read-only" along with the file
      } catch (InterruptedException x) {
        throw new IOException(x);
      } catch (IOException x) {
        if (all) throw x;
        LOG.warn("Kept settings: {} could not be copied: {}", e.getKey(), x.toString());
      }
    }
  }

  private static void writable(Path p) {
    if (Files.isRegularFile(p) && !Files.isWritable(p)) p.toFile().setWritable(true);
  }

  private static void delete(Path p) throws IOException {
    writable(p);
    Files.deleteIfExists(p);
  }

  /** One kept copy takes the place of another; file by file when another program holds one of them open. */
  private void replaceFolder(String target, String source) throws IOException {
    Path to = home.resolve(target);
    Path from = home.resolve(source);
    if (!Files.isDirectory(from)) return;
    try {
      if (Files.isDirectory(to)) {
        List<Path> all = new ArrayList<>();
        try (var walk = Files.walk(to)) { walk.forEach(all::add); }
        for (int i = all.size() - 1; i >= 0; i--) delete(all.get(i));
      }
      Files.move(from, to);
    } catch (IOException inUse) {
      LOG.debug("Kept settings: {} is in use, copying instead: {}", target, inUse.toString());
      copy(below(source), target, false);
      perhapsYours(target, names(from.resolve(PERHAPS)));
      Files.deleteIfExists(from.resolve(COMPLETE));
      Files.deleteIfExists(from.resolve(CARRIED));
    }
  }

  private String marker() {
    return number(MARKER);
  }

  private String number(String file) {
    String text = readSmall(config.resolve(file));
    if (text == null) return null;
    for (String line : text.split("\r?\n")) if (!line.isBlank() && !line.startsWith("#")) return line.trim();
    return null;
  }

  private void perhapsYours(String copy, Set<String> files) throws IOException {
    Path list = home.resolve(copy).resolve(PERHAPS);
    if (files.isEmpty()) Files.deleteIfExists(list);
    else write(list, String.join("\n", files) + "\n");
  }

  private static Set<String> names(Path list) throws IOException {
    return Files.isRegularFile(list) ? new TreeSet<>(Files.readAllLines(list, StandardCharsets.UTF_8)) : Set.of();
  }

  private static final String HERE_TEXT = "# Brass & Arcana: Compat Fixes put this here (see the folder " + FOLDER + " next to config).\n"
      + "# Making a modpack? Leave this file out of it.\n";

  private void newId() throws IOException {
    String id = UUID.randomUUID().toString().substring(0, 13);
    write(config.resolve(MARKER), "# Brass & Arcana: Compat Fixes put this here to notice when a modpack update replaces this folder,\n"
        + "# so that it can carry your own settings over (see the folder " + FOLDER + " next to config).\n" + id + "\n");
    write(config.resolve(HERE), HERE_TEXT + id + "\n");
    write(home.resolve("id.txt"), id);
  }

  private void writeReadme() throws IOException {
    Path readme = home.resolve("README.txt");
    if (Files.exists(readme)) return;
    write(readme, String.join(System.lineSeparator(),
        "Brass & Arcana: Compat Fixes keeps copies of your personal settings files here.",
        "",
        "When a modpack update replaces the config folder, the settings you had changed are put into the new files",
        "(video and shader choice, minimap, camera, JEI bookmarks, key markers and other client settings).",
        "Settings you never touched take the pack's new values. Nothing here is sent anywhere.",
        "",
        "yours          your settings when the game last started or closed",
        "pack           the same files as the modpack brought them",
        "before-update  your settings from before the last update",
        "last-update.txt  what the last update carried over",
        "",
        "To switch this off, put an empty file named off.txt into this folder.",
        "Making a modpack? Leave this folder and config/" + HERE + " out of it.", ""));
  }

  private static String readSmall(Path p) {
    try {
      return Files.isRegularFile(p) && Files.size(p) < 4096 ? Files.readString(p, StandardCharsets.UTF_8).trim() : null;
    } catch (IOException e) {
      return null;
    }
  }

  /** The text of a file, or null if it is not plain text. */
  private static String text(Path p) throws IOException {
    try {
      return Files.readString(p, StandardCharsets.UTF_8);
    } catch (CharacterCodingException e) {
      return null;
    }
  }

  /** Never leaves half a file behind: the new text takes the old one's place in one step where the system allows it. */
  private static void write(Path file, String text) throws IOException {
    Files.createDirectories(file.getParent());
    Path tmp = file.resolveSibling(file.getFileName() + ".kept-tmp");
    try {
      Files.writeString(tmp, text, StandardCharsets.UTF_8);
      try {
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      } catch (IOException notInOneStep) {
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
      }
    } finally {
      Files.deleteIfExists(tmp);
    }
  }

  private static String rel(Path root, Path p) {
    return root.relativize(p).toString().replace('\\', '/');
  }

  // ------------------------------------------------------------------ Auto Settings Adjuster

  /**
   * What Auto Settings Adjuster last wrote into which setting (its pack-values.txt). Those values are not the player's:
   * Auto sets them again by itself, and would take a value carried over here for the pack's own.
   */
  private static final class AutoValues {
    private final Map<String, List<String[]>> byFile = new LinkedHashMap<>();

    static AutoValues read(Path records) {
      AutoValues a = new AutoValues();
      try {
        if (!Files.isRegularFile(records)) return a;
        for (String line : Files.readAllLines(records, StandardCharsets.UTF_8)) {
          if (line.isBlank() || line.startsWith("#")) continue;
          String[] p = line.split(" \\| ", -1); // file | path|?other path | own value | written [| earlier ; earlier]
          if (p.length < 4) continue;
          a.byFile.computeIfAbsent("config/" + p[0].trim().toLowerCase(Locale.ROOT), k -> new ArrayList<>()).add(p);
        }
      } catch (IOException | RuntimeException e) {
        LOG.debug("Kept settings: Auto's records not read: {}", e.toString());
      }
      return a;
    }

    private String[] record(String file, String key) {
      for (String[] p : byFile.getOrDefault(file.toLowerCase(Locale.ROOT), List.of())) {
        for (String path : p[1].trim().split("\\|")) {
          if (path.startsWith("?") ? key.equals(path.substring(1)) || key.endsWith("." + path.substring(1)) : key.equals(path)) return p;
        }
      }
      return null;
    }

    boolean wrote(String file, String key, String value) {
      String[] p = record(file, key);
      if (p == null) return false;
      Set<String> all = new HashSet<>();
      all.add(p[3].trim());
      if (p.length > 4) for (String v : p[4].split(" ; ")) all.add(v.trim());
      for (String v : all) if (same(v, value)) return true;
      return false;
    }

    boolean isOwn(String file, String key, String value) {
      String own = own(file, key);
      return own != null && same(own, value);
    }

    /** The value that was there before Auto, or null if not known. */
    String own(String file, String key) {
      String[] p = record(file, key);
      return p == null || p[2].trim().equals("?") ? null : p[2].trim();
    }

    private static boolean same(String a, String b) {
      if (a.equalsIgnoreCase(b)) return true;
      try {
        return Math.abs(Double.parseDouble(a) - Double.parseDouble(b)) < 1e-6;
      } catch (NumberFormatException e) {
        return false;
      }
    }
  }
}
