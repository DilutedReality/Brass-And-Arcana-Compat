package gg.compat.weather2fix.mixin.irisveil;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.regex.Pattern;

/**
 * Iris Veil Compat 0.4.0 draws Create Aeronautics' Levitite with the shader pack's own programs. With Complementary
 * (the pack's recommended shaders) two things go wrong:
 * - Complementary's "Colored Lighting" reads gl_VertexID / gl_InstanceID in its shadow program to fill its light
 *   voxel map. Iris Veil then refuses to build Levitite's shadow program ("Expected a post-Iris vertex shader without
 *   vertex IDs"), so Levitite casts no shadow. Levitite needs neither value, so they are read as constants.
 * - Levitite's faint ghost layers around a ship fade out against the scene depth, which the shader-pack version does
 *   not reproduce, so they showed as solid pink shells around whole ships. Outside the shadow pass only the Levitite
 *   blocks themselves (layer 0) are drawn.
 * Written for Iris Veil Compat 0.4.0 (leon-o/iris-veil-compat, LGPL-3.0); this changes the shader text Iris Veil works
 * on, not Iris Veil itself. If a later version changes these methods, the fix is skipped.
 */
@Pseudo
@Mixin(targets = "top.leonx.irisveil.compat.aeronautics.LevititeTessellationTransformer", remap = false)
public abstract class IrisVeilLevititeMixin {
  @Unique private static final Pattern GG_VERTEX_ID = Pattern.compile("\\bgl_VertexID\\b");
  @Unique private static final Pattern GG_INSTANCE_ID = Pattern.compile("\\bgl_InstanceID\\b");
  @Unique private static final String GG_SKIP_GHOSTS = "if (layerIndex != 0) discard;";

  /** transform(packVertex, nativeVertex, nativeControl, nativeEvaluation): the first one is the shader pack's vertex shader. */
  @ModifyVariable(method = "transform", at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
  private static String gg$noVertexIds(String packVertex) {
    if (packVertex == null) return null;
    String s = GG_VERTEX_ID.matcher(packVertex).replaceAll("1");
    return GG_INSTANCE_ID.matcher(s).replaceAll("0");
  }

  @WrapMethod(method = "patchFragment", remap = false)
  private static String gg$skipGhostLayers(String packFragment, String nativeFragment, boolean shadow, Operation<String> original) {
    if (!shadow && nativeFragment != null && nativeFragment.contains("layerIndex") && !nativeFragment.contains(GG_SKIP_GHOSTS)) {
      nativeFragment = nativeFragment.replaceFirst("void\\s+main\\s*\\(\\s*\\)\\s*\\{", "void main() {\n    " + GG_SKIP_GHOSTS + "\n");
    }
    return original.call(packFragment, nativeFragment, shadow);
  }
}
