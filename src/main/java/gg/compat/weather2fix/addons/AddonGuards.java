package gg.compat.weather2fix.addons;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;

import java.lang.reflect.Method;

/**
 * Checks used by the guards around add-ons that call a method which the installed version of the mod they extend no
 * longer has in that form. Without a guard the game closes with NoSuchMethodError the moment that code runs (found
 * with tools/test-programs/LinkCheck.java). Each check looks at the installed mod itself, so a guard switches itself
 * off once the add-on or the mod is updated and the two fit again.
 */
public final class AddonGuards {
  private static Boolean breachingGunSound;
  private static Boolean pncBeltWrench;
  private static Boolean arsRainbow;

  private AddonGuards() {}

  /**
   * TaCZ Tactical Breaching 1.0.7 plays a far-away shot with the sound of the gun by calling
   * GunDisplayInstance.getSounds(String) and expecting a sound ID back. The official TaCZ 1.2.0 returns a sound
   * data object there, so the call ends in NoSuchMethodError and the game closes on the first far-away shot.
   */
  public static boolean breachingGunSoundUsable() {
    if (breachingGunSound == null) {
      breachingGunSound = returns("com.tacz.guns.client.resource.GunDisplayInstance", "getSounds", ResourceLocation.class);
      if (!breachingGunSound) note("TaCZ Tactical Breaching: far-away shots use its generic sound (its gun-sound code is written for another TaCZ version)");
    }
    return breachingGunSound;
  }

  /**
   * PneumaticCraft 8.2.24 hands a wrench click on a Create belt to BeltSlicer.useWrench and expects the old result
   * type. Create 6.0.10 returns another type, so a Pneumatic Wrench used on a belt ends in NoSuchMethodError.
   */
  public static boolean pncBeltWrenchUsable() {
    if (pncBeltWrench == null) {
      pncBeltWrench = returns("com.simibubi.create.content.kinetics.belt.BeltSlicer", "useWrench", InteractionResult.class);
      if (!pncBeltWrench) note("PneumaticCraft: its wrench leaves Create belts alone (its belt code is written for another Create version; use the Create wrench on belts)");
    }
    return pncBeltWrench;
  }

  /**
   * Ars Elemental 0.7.10.4 asks a spell projectile isRainbow() in its Rainbow Prism Lens. Ars Nouveau 5.13.5 has no
   * such method, so a spell that reaches a prism with that lens ends in NoSuchMethodError.
   */
  public static boolean arsRainbowUsable() {
    if (arsRainbow == null) {
      arsRainbow = returns("com.hollingsworth.arsnouveau.common.entity.EntityProjectileSpell", "isRainbow", boolean.class);
      if (!arsRainbow) note("Ars Elemental: the Rainbow Prism Lens works out the rainbow colour by itself (it asks Ars Nouveau for a method this version does not have)");
    }
    return arsRainbow;
  }

  /** What isRainbow() would have answered: the projectile already has the rainbow particle colour. */
  public static boolean isRainbowSpell(Entity projectile) {
    try {
      Object colour = projectile.getClass().getMethod("getParticleColor").invoke(projectile);
      return colour != null && colour.getClass().getSimpleName().toLowerCase(java.util.Locale.ROOT).contains("rainbow");
    } catch (Throwable t) {
      return false;
    }
  }

  /** True when the class has a public method of that name with that result type. */
  private static boolean returns(String className, String method, Class<?> result) {
    try {
      Class<?> c = Class.forName(className, false, AddonGuards.class.getClassLoader());
      for (Method m : c.getMethods()) if (m.getName().equals(method) && m.getReturnType() == result) return true;
    } catch (Throwable ignored) {
      // the mod is not installed, or the class is gone
    }
    return false;
  }

  private static void note(String text) {
    System.out.println("[gg_compat_fixes] " + text);
  }
}
