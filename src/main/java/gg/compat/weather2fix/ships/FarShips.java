package gg.compat.weather2fix.ships;

import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import dev.ryanhcode.sable.sublevel.storage.HoldingSubLevel;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunk;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunkMap;
import gg.compat.weather2fix.mixin.ships.HoldingChunkMapAccess;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Vector3dc;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Far ships stay visible. SSRD draws ships from far away, but Sable stores a ship as soon as the land under it unloads,
 * so past the server's view distance there was no ship left to draw.
 *
 * <p>For every player with SSRD (and this mod since 2.7.3, see FarShipsPayload), ships within that player's SSRD distance stay
 * loaded, and stored ones are loaded, one at a time. Nothing changes for a ship with ticking land under it. A ship that Sable would have stored is <b>paused</b>
 * instead: it holds its position, its engines, blocks and entities don't tick, and nothing pushes it. So, like a stored
 * ship, it doesn't drift off or burn fuel. It wakes up when somebody comes near.
 *
 * <p>To other mods a paused ship looks stored: it is missing from the lists they get (see forCaller), so storms, fire or
 * water pressure can't damage a ship that can't react. Trains and a few others are left to Sable (see LeaveAlone).
 *
 * <p>The land under these ships is loaded but doesn't tick (chunk level 33). Server thread only.
 * Settings: FarShipsSettings; operators can switch it with /farships on|off.
 */
public final class FarShips {
  private static final Logger LOG = LoggerFactory.getLogger("gg_compat_fixes");
  private static final boolean DEBUG = Boolean.getBoolean("gg.farships.debug"); // logs every ship that pauses or wakes up
  private static final int EVERY_TICKS = 10;
  private static final double KEEP_EXTRA = 64;    // a loaded ship stays this many blocks longer, so it can't flicker at the edge
  private static final int MARGIN = 16;           // blocks around a ship that are loaded too, so it can't leave its land between two passes
  /** Sable stores a ship when one chunk under it is missing, and needs all of them to load it. Far and Wide: only when all are missing. */
  private static final boolean STRICT = !ModList.get().isLoaded("sablefarandwide");
  private static final int MAX_LAND = 1500;       // a ship over more chunks than this (broken bounds) is left to Sable
  /** Keeps land loaded without ticking it; runs out by itself when it is no longer renewed. */
  private static final TicketType<ChunkPos> LAND =
      TicketType.create("gg_far_ships", Comparator.comparingLong(ChunkPos::toLong), 100);

  private static final int RETRY_TICKS = 1200;    // a stored ship that didn't load gets its next turn after this
  private static final StackWalker CALLER = StackWalker.getInstance();
  private static final String ME = FarShips.class.getName();
  private static final String[] MAY_SEE_ALL = {"dev.ryanhcode.sable.", "net.ranold.ssrd.", "com.bcj.sablefarandwide.", "gg.compat.weather2fix.ships.", "net.minecraft."};

  private static final Map<ServerLevel, State> STATES = new IdentityHashMap<>();
  private static Boolean hooked;                  // are all the hooks of this class in place?
  private static final Set<String> TOLD = new HashSet<>(); // for the test log: who was told about fewer ships
  private static boolean stopping;                // the server is shutting down: mods save their ships, so nobody may miss one
  private static int asked;                       // for the test log: how often other code asked for the ships

  private static final class State {
    LongOpenHashSet land = new LongOpenHashSet();                                          // land that counts as loaded for Sable
    LongOpenHashSet held = new LongOpenHashSet();                                          // every chunk this class keeps loaded
    LongOpenHashSet empty = new LongOpenHashSet();                                         // storage chunks that had no ship last time
    Set<ServerSubLevel> paused = Collections.newSetFromMap(new IdentityHashMap<>());       // held in place, no engines
    Set<ServerSubLevel> asleep = Collections.newSetFromMap(new IdentityHashMap<>());       // paused, and blocks and entities don't tick
    final Map<ServerSubLevel, Boolean> fresh = new IdentityHashMap<>();                    // ships that came since the last pass: paused?
    final Set<ServerSubLevel> known = Collections.newSetFromMap(new IdentityHashMap<>());  // ships that the last pass has judged
    final Map<UUID, Long> tried = new HashMap<>();                                         // when Sable was last told to load this ship
    final LongOpenHashSet stored = new LongOpenHashSet();                                  // chunks that ships are stored in
    boolean scanned;

    boolean isPaused(ServerSubLevel ship) {
      if (land.isEmpty()) return false;
      if (known.contains(ship)) return paused.contains(ship);
      Boolean answer = fresh.get(ship);
      if (answer == null && !isPlaced(ship)) return false;
      if (answer == null) fresh.put(ship, answer = arrivedFar(ship, land)); // so a ship loaded from afar never moves, not even one tick
      return answer;
    }
  }

  private record Viewer(double x, double y, double z, double range) {
    boolean sees(Vector3dc p, double extra) {
      double r = range + extra;
      return p.distanceSquared(x, y, z) < r * r;
    }
  }

  private FarShips() {}

  // ---- questions from the mixins ----

  /** Is this land kept for a far ship? Then Sable must not store the ship because of it. */
  public static boolean keepsLand(ServerLevel level, int chunkX, int chunkZ) {
    State s = STATES.get(level);
    return s != null && !s.land.isEmpty() && s.land.contains(ChunkPos.asLong(chunkX, chunkZ));
  }

  public static boolean isPaused(ServerSubLevel ship) {
    if (STATES.isEmpty()) return false;
    State s = STATES.get(ship.getLevel());
    return s != null && s.isPaused(ship);
  }

  /**
   * Is this chunk part of a paused ship (its own blocks, not the land under it)? A ship that was just loaded ticks its blocks
   * for 10 to 20 ticks first: ropes between ships only exist after that, and without them Sable would store the ships apart.
   */
  public static boolean isPausedPlot(ServerLevel level, long chunk) {
    State s = STATES.get(level);
    if (s == null || s.asleep.isEmpty()) return false;
    ServerSubLevelContainer ships = SubLevelContainer.getContainer(level);
    if (ships == null || !ships.inBounds(ChunkPos.getX(chunk), ChunkPos.getZ(chunk))) return false;
    LevelPlot plot = ships.getPlot(new ChunkPos(chunk));
    return plot != null && plot.getSubLevel() instanceof ServerSubLevel ship && s.asleep.contains(ship);
  }

  public static boolean isPausedEntity(ServerLevel level, Entity entity) {
    State s = STATES.get(level);
    return s != null && !s.asleep.isEmpty() && !(entity instanceof Player) && !entity.hasExactlyOnePlayerPassenger()
        && isPausedPlot(level, entity.chunkPosition().toLong());
  }

  /** In the tick a ship is built, Sable hasn't measured it yet: its bounds are still at 0 0 0. */
  private static boolean isPlaced(ServerSubLevel ship) {
    BoundingBox3dc b = ship.boundingBox();
    return b.maxX() - b.minX() > 0.5; // a measured ship is at least one block wide
  }

  /** A ship that was just loaded: paused if it stands over land that is only there for far ships. */
  private static boolean arrivedFar(ServerSubLevel ship, LongOpenHashSet kept) {
    LongArrayList under = new LongArrayList();
    if (LeaveAlone.has(ship.getUniqueId()) || !addLand(ship.boundingBox(), 0, under)) return false;
    boolean far = false;
    for (LongIterator it = under.iterator(); it.hasNext(); ) {
      long c = it.nextLong();
      if (ship.getLevel().shouldTickBlocksAt(c)) return false;
      far |= kept.contains(c);
    }
    return far;
  }

  /** The ships as the caller may see them: all for Sable, SSRD and the game itself, only the awake ones for other mods. */
  public static List<ServerSubLevel> forCaller(ServerLevel level, List<ServerSubLevel> all) {
    State s = STATES.get(level);
    if (s == null || s.land.isEmpty() || all.isEmpty() || !level.getServer().isSameThread()) return all;
    if (DEBUG) asked++;
    String caller = CALLER.walk(frames -> frames.filter(f -> !(f.getClassName().equals(ME) && f.getMethodName().equals("forCaller"))
        && !f.getMethodName().contains("getAllSubLevels") && !f.getMethodName().contains("gg$hidePaused")).findFirst())
        .map(StackWalker.StackFrame::getClassName).orElse("");
    for (String name : MAY_SEE_ALL) if (caller.startsWith(name)) return all;
    List<ServerSubLevel> awake = new ArrayList<>(all.size());
    for (ServerSubLevel ship : all) if (!s.isPaused(ship)) awake.add(ship);
    if (awake.size() == all.size()) return all;
    if (DEBUG && TOLD.add(caller)) LOG.info("Far ships: hid {} of {} ships from {}", all.size() - awake.size(), all.size(), caller);
    return awake;
  }

  /** The same for a list of ships that another mod keeps itself. */
  public static <T> Map<UUID, T> withoutPaused(Map<UUID, T> ships) {
    if (STATES.isEmpty() || ships.isEmpty()) return ships;
    Map<UUID, T> awake = null;
    for (Map.Entry<UUID, T> e : ships.entrySet()) {
      if (!(e.getValue() instanceof ServerSubLevel ship) || !ship.getLevel().getServer().isSameThread() || !isPaused(ship)) continue;
      if (awake == null) awake = new HashMap<>(ships);
      awake.remove(e.getKey());
    }
    if (awake == null) return ships;
    if (DEBUG && TOLD.add("submarines")) LOG.info("Far ships: hid {} of {} submarines", ships.size() - awake.size(), ships.size());
    return awake;
  }

  /** Puts a paused ship back where it was, after a physics step. */
  public static void hold(PhysicsPipeline pipeline, ServerSubLevel ship) {
    Pose3dc pose = ship.logicalPose();
    pipeline.teleport(ship, pose.position(), pose.orientation());
    pipeline.resetVelocity(ship);
    ship.latestLinearVelocity.zero();
    ship.latestAngularVelocity.zero();
  }

  /** Sable changed what is stored in this chunk. */
  public static void noteStored(ServerLevel level, ChunkPos pos) {
    STATES.computeIfAbsent(level, l -> new State()).stored.add(pos.toLong());
  }

  /** Sable deleted this chunk's storage: no ship is stored there any more. */
  public static void forgetStored(ServerLevel level, ChunkPos pos) {
    State s = STATES.get(level);
    if (s != null) s.stored.remove(pos.toLong());
  }

  /** Land that is only loaded for a far ship. Its sleeping mobs must not count towards the mob limit around the players. */
  public static boolean isAsleepLand(ServerLevel level, long chunk) {
    State s = STATES.get(level);
    return s != null && s.held.contains(chunk) && !level.shouldTickBlocksAt(chunk);
  }

  // ---- the work, twice a second per dimension ----

  public static void onLevelUnload(LevelEvent.Unload event) {
    if (event.getLevel() instanceof ServerLevel level) STATES.remove(level);
  }

  public static void onServerStopping(ServerStoppingEvent event) {
    stopping = true;
    STATES.clear();
  }

  public static void onServerStopped(ServerStoppedEvent event) {
    stopping = false;
    STATES.clear();
  }

  public static void onLevelTick(LevelTickEvent.Pre event) {
    if (stopping || !(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % EVERY_TICKS != 0) return;
    ServerSubLevelContainer ships = SubLevelContainer.getContainer(level);
    if (ships == null || ships.physicsSystem() == null) return;
    if (!level.tickRateManager().runsNormally()) return; // /tick freeze: Sable doesn't read its storage either
    if (hooked == null) hooked = Hooks.inPlace();
    try {
      pass(level, ships);
    } catch (LinkageError | ClassCastException e) { // Sable changed something that Hooks doesn't know
      hooked = false;
      STATES.clear();
      LOG.warn("Far ships are off: Sable changed in an update", e);
    }
  }

  private static void pass(ServerLevel level, ServerSubLevelContainer ships) {
    List<Viewer> viewers = FarShipsSettings.ON.get() && hooked ? viewers(level) : List.of();
    State s = STATES.get(level);
    if (viewers.isEmpty() && (s == null || s.land.isEmpty() && s.held.isEmpty())) return;
    if (s == null) STATES.put(level, s = new State());

    LongOpenHashSet land = new LongOpenHashSet(), held = new LongOpenHashSet();
    Set<ServerSubLevel> paused = Collections.newSetFromMap(new IdentityHashMap<>());
    if (!viewers.isEmpty()) {
      if (!s.scanned) scan(level, ships, s);
      List<Group> groups = groups(ships);
      LongOpenHashSet off = landLeftAlone(ships, groups);
      int used = keepLoadedShips(level, groups, off, viewers, s, land, held, paused);
      loadStoredShips(level, ships, off, viewers, s, land, held, FarShipsSettings.MAX_LOADED.get() * 9 / 10 - used);
      for (LongIterator it = held.iterator(); it.hasNext(); ) {
        ChunkPos pos = new ChunkPos(it.nextLong());
        level.getChunkSource().addRegionTicket(LAND, pos, 0, pos);
      }
    }

    PhysicsPipeline pipeline = ships.physicsSystem().getPipeline();
    if (DEBUG) log(level, ships, s.paused, paused);
    Set<ServerSubLevel> asleep = Collections.newSetFromMap(new IdentityHashMap<>());
    for (ServerSubLevel ship : paused) if (s.known.contains(ship)) asleep.add(ship);
    s.asleep = asleep;
    s.known.clear();
    for (ServerSubLevel ship : new ArrayList<>(ships.getAllSubLevels())) {
      s.known.add(ship);
      if (!ship.isRemoved() && !paused.contains(ship) && (s.paused.contains(ship) || s.fresh.getOrDefault(ship, false))) pipeline.wakeUp(ship);
    }
    if (viewers.isEmpty()) s.known.clear(); // don't hold on to ships that Sable stores now
    s.fresh.clear();
    s.land = land;
    s.held = held;
    s.paused = paused;
  }

  private static void log(ServerLevel level, ServerSubLevelContainer ships, Set<ServerSubLevel> before, Set<ServerSubLevel> now) {
    if (level.getGameTime() % 100 == 0) {
      LOG.info("Far ships: {} asked for the ships {} times in 100 ticks", level.dimension().location(), asked);
      asked = 0;
    }
    for (ServerSubLevel ship : ships.getAllSubLevels()) {
      boolean paused = now.contains(ship), changed = before.contains(ship) != paused;
      if (!changed && level.getGameTime() % 100 != 0) continue;
      Vector3dc p = ship.logicalPose().position();
      LOG.info("Far ships: {} {} at {} {} {}", ship.getUniqueId().toString().substring(0, 8),
          (changed ? "now " : "") + (ship.isRemoved() ? "removed" : paused ? "paused" : "awake"),
          String.format("%.3f", p.x()), String.format("%.3f", p.y()), String.format("%.3f", p.z()));
    }
  }

  public static void registerCommand(RegisterCommandsEvent event) {
    event.getDispatcher().register(Commands.literal("farships").requires(s -> s.hasPermission(2))
        .executes(c -> say(c.getSource()))
        .then(Commands.literal("on").executes(c -> turn(true, c.getSource())))
        .then(Commands.literal("off").executes(c -> turn(false, c.getSource()))));
  }

  private static int turn(boolean on, CommandSourceStack source) {
    FarShipsSettings.ON.set(on);
    FarShipsSettings.ON.save();
    return say(source);
  }

  private static int say(CommandSourceStack source) {
    int paused = 0;
    for (State s : STATES.values()) paused += s.paused.size();
    String text = "Far ships are " + (!FarShipsSettings.ON.get() ? "off: ships far from every player are stored."
        : Boolean.FALSE.equals(hooked) ? "off: Sable or another mod they need changed in an update, see the server log."
        : "on: " + paused + " ships are kept in view and paused right now.");
    source.sendSuccess(() -> Component.literal(text), true);
    return paused;
  }

  private static List<Viewer> viewers(ServerLevel level) {
    List<Viewer> out = new ArrayList<>();
    for (ServerPlayer p : level.players()) {
      if (!p.connection.hasChannel(FarShipsPayload.TYPE)) continue;
      int chunks = Math.min(Ssrd.distance(p), FarShipsSettings.MAX_CHUNKS.get());
      if (chunks > 0) out.add(new Viewer(p.getX(), p.getY(), p.getZ(), chunks * 16.0));
    }
    return out;
  }

  /** Squared, to the nearest player who sees this place; Double.MAX_VALUE when nobody does. */
  private static double distance(List<Viewer> viewers, Vector3dc pos, double extra) {
    double d = Double.MAX_VALUE;
    for (Viewer v : viewers) if (v.sees(pos, extra)) d = Math.min(d, pos.distanceSquared(v.x, v.y, v.z));
    return d;
  }

  /** Ships that hang together (ropes, bearings) are stored together, so they are kept and paused together. */
  private static final class Group {
    final Collection<ServerSubLevel> parts;
    final LongArrayList under = new LongArrayList();
    boolean usable = true, leftAlone, keep;
    boolean awake;                               // over land that ticks for another reason than this class: a player, a chunk loader
    double distance = Double.MAX_VALUE;          // squared, to the nearest viewer that sees it

    Group(Collection<ServerSubLevel> parts) {
      this.parts = parts;
    }
  }

  private static List<Group> groups(ServerSubLevelContainer ships) {
    Set<SubLevel> done = Collections.newSetFromMap(new IdentityHashMap<>());
    List<Group> groups = new ArrayList<>();
    for (ServerSubLevel ship : new ArrayList<>(ships.getAllSubLevels())) {
      if (ship.isRemoved() || !done.add(ship)) continue;
      Group g = new Group(new ArrayList<>(SubLevelHelper.getLoadingDependencyChain(ship)));
      if (!g.parts.contains(ship)) g.parts.add(ship);
      done.addAll(g.parts);
      for (ServerSubLevel part : g.parts) {
        if (!isPlaced(part)) g.usable = false;
        else if (!addLand(part.boundingBox(), 0, g.under) || LeaveAlone.has(part.getUniqueId())) g.leftAlone = true;
      }
      groups.add(g);
    }
    return groups;
  }

  /**
   * The land under ships that are left to Sable (see LeaveAlone). Sable asks about land, not about ships: land kept for a
   * neighbour would keep such a ship loaded too, but running. So nothing is kept there, nor for ships that touch that land.
   */
  private static LongOpenHashSet landLeftAlone(ServerSubLevelContainer ships, List<Group> groups) {
    LongOpenHashSet off = new LongOpenHashSet();
    List<LongArrayList> others = new ArrayList<>();
    for (Group g : groups) if (g.leftAlone) off.addAll(g.under); else if (g.usable) others.add(g.under);
    if (ships.getHoldingChunkMap() != null) {
      HoldingChunkMapAccess access = (HoldingChunkMapAccess) ships.getHoldingChunkMap();
      for (Map.Entry<UUID, HoldingSubLevel> stored : access.gg$allHoldingSubLevels().entrySet()) {
        LongArrayList under = new LongArrayList();
        if (addGroupLand(access, stored.getValue(), 0, under) && !leaveAlone(stored.getKey(), stored.getValue())) others.add(under);
        else off.addAll(under);
      }
    }
    while (!off.isEmpty() && others.removeIf(under -> {
      if (!overlaps(under, off)) return false;
      off.addAll(under);
      return true;
    })) {}
    return off;
  }

  private static boolean leaveAlone(UUID id, HoldingSubLevel stored) {
    return LeaveAlone.has(id) || stored.data().dependencies().stream().anyMatch(LeaveAlone::has);
  }

  /** Returns how many chunks it keeps loaded that wouldn't tick without it. */
  private static int keepLoadedShips(ServerLevel level, List<Group> groups, LongOpenHashSet off, List<Viewer> viewers, State s,
      LongOpenHashSet land, LongOpenHashSet held, Set<ServerSubLevel> paused) {
    groups.removeIf(g -> !g.usable || g.leftAlone || overlaps(g.under, off));
    for (Group g : groups) {
      for (LongIterator it = g.under.iterator(); it.hasNext(); ) g.awake |= level.shouldTickBlocksAt(it.nextLong());
      for (ServerSubLevel part : g.parts) g.distance = Math.min(g.distance, distance(viewers, part.logicalPose().position(), KEEP_EXTRA));
    }
    groups.sort(Comparator.comparingDouble(g -> g.distance));
    int used = 0;
    for (Group g : groups) {
      if (g.distance == Double.MAX_VALUE || !g.awake && used + g.under.size() > FarShipsSettings.MAX_LOADED.get()) continue;
      used += keep(level, g, off, land, held);
    }
    // land that is kept for one ship also keeps its neighbours over the same land loaded, so they have to be paused too
    for (boolean more = true; more; ) {
      more = false;
      for (Group g : groups) if (!g.keep && overlaps(g.under, land)) { used += keep(level, g, off, land, held); more = true; }
    }
    for (Group g : groups) {
      if (!g.keep) continue;
      for (ServerSubLevel part : g.parts) s.tried.remove(part.getUniqueId());
      if (!g.awake) paused.addAll(g.parts);
    }
    return used;
  }

  private static int keep(ServerLevel level, Group g, LongOpenHashSet off, LongOpenHashSet land, LongOpenHashSet held) {
    g.keep = true;
    int used = 0;
    for (LongIterator it = g.under.iterator(); it.hasNext(); ) {
      long c = it.nextLong();
      held.add(c);
      if (!isLoaded(level, c)) continue; // for Sable, land in the set below is there: it would wait for this chunk
      if (land.add(c) && !level.shouldTickBlocksAt(c)) used++;
    }
    if (g.awake && STRICT) { // it may move: Sable stores a ship at once when it touches a chunk that isn't loaded
      LongArrayList around = new LongArrayList();
      for (ServerSubLevel part : g.parts) addLand(part.boundingBox(), MARGIN, around);
      for (LongIterator it = around.iterator(); it.hasNext(); ) {
        long c = it.nextLong();
        if (off.contains(c)) continue;
        held.add(c);
        if (isLoaded(level, c)) land.add(c);
      }
    }
    return used;
  }
  private static boolean overlaps(LongArrayList chunks, LongOpenHashSet land) {
    for (LongIterator it = chunks.iterator(); it.hasNext(); ) if (land.contains(it.nextLong())) return true;
    return false;
  }

  private record Stored(UUID id, HoldingSubLevel ship, double distance) {}

  /** room: how many more chunks may be loaded. */
  private static void loadStoredShips(ServerLevel level, ServerSubLevelContainer ships, LongOpenHashSet off, List<Viewer> viewers, State s,
      LongOpenHashSet land, LongOpenHashSet held, int room) {
    SubLevelHoldingChunkMap holding = ships.getHoldingChunkMap();
    if (holding == null) return;
    HoldingChunkMapAccess access = (HoldingChunkMapAccess) holding;
    // loading the chunk a ship is stored in makes Sable read the ship's data
    LongOpenHashSet empty = new LongOpenHashSet();
    for (LongIterator it = s.stored.iterator(); it.hasNext(); ) {
      long c = it.nextLong();
      double x = ChunkPos.getX(c) * 16 + 8, z = ChunkPos.getZ(c) * 16 + 8;
      boolean near = false;
      for (Viewer v : viewers) near |= Mth.square(x - v.x) + Mth.square(z - v.z) < Mth.square(v.range + 256);
      if (!near) continue;
      SubLevelHoldingChunk chunk = access.gg$loadedHoldingChunks().get(c);
      boolean nothing = chunk != null ? chunk.isEmpty() && !chunk.getLoadedHoldingSubLevels().iterator().hasNext() : isLoaded(level, c);
      if (nothing && s.empty.contains(c)) { it.remove(); continue; } // twice in a row: Sable reads the storage a tick after the chunk loads
      if (nothing) empty.add(c);
      held.add(c);
    }
    s.empty = empty;
    // then the land under it and around it; when that is there, Sable loads the ship itself. One ship at a time, the nearest first
    List<Stored> near = new ArrayList<>();
    for (Map.Entry<UUID, HoldingSubLevel> entry : access.gg$allHoldingSubLevels().entrySet()) {
      double d = distance(viewers, entry.getValue().data().pose().position(), 0);
      if (d == Double.MAX_VALUE || leaveAlone(entry.getKey(), entry.getValue())) continue;
      Long last = s.tried.get(entry.getKey());
      if (last != null && level.getGameTime() - last < RETRY_TICKS) continue; // it didn't load: let the others go first
      near.add(new Stored(entry.getKey(), entry.getValue(), d));
    }
    near.sort(Comparator.comparingDouble(Stored::distance));
    UUID next = null;
    LongArrayList nextLand = null;
    for (Stored stored : near) {
      LongArrayList around = new LongArrayList(), below = new LongArrayList();
      if (!addGroupLand(access, stored.ship, MARGIN, around) || !addGroupLand(access, stored.ship, 0, below) || overlaps(below, off)) continue;
      int more = 0;
      for (LongIterator it = around.iterator(); it.hasNext(); ) if (!held.contains(it.nextLong())) more++;
      if (more > room) continue;
      room -= more;
      boolean ready = true;
      for (LongIterator it = around.iterator(); it.hasNext(); ) {
        long c = it.nextLong();
        held.add(c);
        ready &= isLoaded(level, c);
      }
      if (ready && next == null) { next = stored.id; nextLand = STRICT ? around : below; }
    }
    if (next == null) return;
    for (LongIterator it = nextLand.iterator(); it.hasNext(); ) {
      long c = it.nextLong();
      if (!off.contains(c)) land.add(c);
    }
    s.tried.put(next, level.getGameTime());
  }
  /** The land of a stored ship and of the ships that hang on it: Sable only loads them together. */
  private static boolean addGroupLand(HoldingChunkMapAccess access, HoldingSubLevel ship, int margin, LongArrayList out) {
    if (!addLand(ship.data().bounds(), margin, out)) return false;
    for (UUID id : ship.data().dependencies()) {
      HoldingSubLevel part = access.gg$allHoldingSubLevels().get(id);
      if (part != null && !addLand(part.data().bounds(), margin, out)) return false;
    }
    return true;
  }

  private static boolean isLoaded(ServerLevel level, long chunk) {
    return level.getChunkSource().getChunkNow(ChunkPos.getX(chunk), ChunkPos.getZ(chunk)) != null;
  }

  /** The chunks that Sable asks about for a ship with these bounds, and those within margin blocks. False: too many. */
  private static boolean addLand(BoundingBox3dc b, int margin, LongArrayList out) {
    int x0 = Mth.floor(b.minX() - 1 - margin) >> 4, x1 = Mth.floor(b.maxX() + 1 + margin) >> 4;
    int z0 = Mth.floor(b.minZ() - 1 - margin) >> 4, z1 = Mth.floor(b.maxZ() + 1 + margin) >> 4;
    if (x1 < x0 || z1 < z0 || (long) (x1 - x0 + 1) * (z1 - z0 + 1) > MAX_LAND) return false;
    for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) out.add(ChunkPos.asLong(x, z));
    return true;
  }

  // ---- where ships are stored: read once from the headers of Sable's region files ----

  private static void scan(ServerLevel level, ServerSubLevelContainer ships, State s) {
    s.scanned = true;
    Path folder = ships.getHoldingChunkMap().getStorage().getFolder();
    Thread t = new Thread(() -> {
      LongOpenHashSet found = new LongOpenHashSet();
      try {
        read(folder, found);
      } catch (IOException | RuntimeException e) {
        LOG.warn("Far ships: could not list the stored ships in {}: {}", folder, e.toString());
      }
      level.getServer().execute(() -> {
        s.stored.addAll(found);
        LOG.info("Far ships: {} chunks with stored ships in {}", found.size(), level.dimension().location());
      });
    }, "gg-far-ships-scan");
    t.setDaemon(true);
    t.start();
  }

  /** r.X.Z.slvlr: 1024 numbers, one per chunk, 0 = no ship is stored there; a file without ships is exactly 4096 bytes. */
  static void read(Path folder, LongOpenHashSet out) throws IOException {
    if (!Files.isDirectory(folder)) return;
    try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "r.*.slvlr")) {
      for (Path file : files) {
        String[] n = file.getFileName().toString().split("\\.");
        if (n.length != 4 || Files.size(file) <= 4096) continue;
        int rx = Integer.parseInt(n[1]), rz = Integer.parseInt(n[2]);
        ByteBuffer head;
        try (var in = Files.newInputStream(file)) {
          head = ByteBuffer.wrap(in.readNBytes(4096));
        }
        for (int i = 0; i < 1024 && head.remaining() >= 4; i++) {
          if (head.getInt() != 0) out.add(ChunkPos.asLong((rx << 5) + (i & 31), (rz << 5) + (i >> 5)));
        }
      }
    }
  }
}
