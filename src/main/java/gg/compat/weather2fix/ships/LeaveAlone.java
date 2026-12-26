package gg.compat.weather2fix.ships;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.neoforged.fml.ModList;

/**
 * Ships that far ships must not keep loaded, because another mod carries on with them while they are stored, or can't be paused:
 * Loconautics trains drive on along their track, its turntables keep turning for them, and it only remembers where a ship's track
 * is when that ship is stored. A submarine that is already imploding is torn apart by a timer, unless it is stored.
 */
final class LeaveAlone {
  private static final String TRAINS = "com.lycoris.loconautics.trainphysics.state.", TRACK = "com.lycoris.loconautics.common.";
  private static final String SUBMARINES = "com.maxenonyme.createsubmarine.submarine.system.";
  private static final String EXTRA = System.getProperty("gg.farships.leave"); // leave this ship alone too: the start of its id
  private static final List<Method> QUESTIONS = new ArrayList<>(); // each one: not null and not false means leave the ship alone
  private static final boolean KNOWN =
      (!ModList.get().isLoaded("loconautics") || add(TRAINS + "SableTrainRegistry", "bySubLevel") && add(TRAINS + "TrainResidency", "ghostOwned")
          && add(TRACK + "turntable.TurntableRegistry", "isPlate") && add(TRACK + "sable.TrackHostFrames", "frameOf"))
      && (!ModList.get().isLoaded("create_submarine") || add(SUBMARINES + "ImplosionSequence", "isBuilding")
          && add(SUBMARINES + "SubmarineSinkingSystem", "isCrashing"));

  private LeaveAlone() {}

  /** False when one of these mods is there but can't be asked. */
  static boolean known() {
    return KNOWN;
  }

  static boolean has(UUID ship) {
    if (EXTRA != null && ship.toString().startsWith(EXTRA)) return true;
    try {
      for (Method question : QUESTIONS) {
        Object answer = question.invoke(null, ship);
        if (answer != null && !Boolean.FALSE.equals(answer)) return true;
      }
      return false;
    } catch (ReflectiveOperationException | RuntimeException e) {
      return true; // can't tell: leave the ship alone
    }
  }

  private static boolean add(String type, String name) {
    try {
      return QUESTIONS.add(Class.forName(type).getMethod(name, UUID.class));
    } catch (ReflectiveOperationException | LinkageError e) {
      return false;
    }
  }
}
