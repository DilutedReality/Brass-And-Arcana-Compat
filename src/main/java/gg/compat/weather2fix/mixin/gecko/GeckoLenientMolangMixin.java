package gg.compat.weather2fix.mixin.gecko;

import com.mojang.datafixers.util.Either;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import software.bernie.geckolib.loading.math.MathValue;
import software.bernie.geckolib.loading.math.Operator;
import software.bernie.geckolib.loading.math.value.Constant;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * GeckoLib drops a whole animation when one of its expressions holds a word it does not know: "NaN" left behind by
 * the model editor, a misspelt variable, a number with a stray letter ("0.9s"). The model editor itself reads such a
 * word as 0, so the animation looked right to its author and silently never plays in the game (in this pack: the
 * supernova of the sun chief in Mowzie's Mobs and four more). Here an unknown word is read the same way: as the
 * number it starts with, or 0. Each one is named once in the log.
 * (MathParser.compileSingleValue returns null for such a word; its caller then throws.)
 */
@Pseudo
@Mixin(targets = "software.bernie.geckolib.loading.math.MathParser", remap = false)
public abstract class GeckoLenientMolangMixin {
  @Unique private static final Logger GG_LOG = LoggerFactory.getLogger("gg_compat_fixes");
  @Unique private static final Set<String> GG_SAID = new HashSet<>();

  @Inject(method = "compileSingleValue", at = @At("RETURN"), cancellable = true, remap = false)
  private static void gg$unknownWordIsNumber(Either<String, List<MathValue>> symbol, CallbackInfoReturnable<MathValue> cir) {
    if (cir.getReturnValue() != null || symbol.left().isEmpty()) return;
    String word = symbol.left().get();
    if (word.isEmpty() || word.startsWith("!")) return;
    double value = 0;
    int end = 0;
    while (end < word.length() && (Character.isDigit(word.charAt(end)) || word.charAt(end) == '.' || (end == 0 && word.charAt(0) == '-'))) end++;
    if (end > 0) {
      try { value = Double.parseDouble(word.substring(0, end)); } catch (NumberFormatException e) { value = 0; }
    }
    synchronized (GG_SAID) {
      if (GG_SAID.size() < 64 && GG_SAID.add(word)) GG_LOG.info("Animation expression: unknown value '{}' read as {}", word, value);
    }
    cir.setReturnValue(new Constant(value));
  }

  /**
   * An expression that ends in an operator with nothing after it ("0-", left behind when a value was deleted in the
   * model editor) is read without that operator. Without this the whole animation is dropped (in Circuits & Sigils:
   * the third melee swing of three LesRaisins Tactical weapons).
   */
  @ModifyVariable(method = "parseSymbols", at = @At("HEAD"), argsOnly = true, remap = false)
  private static List<Either<String, List<MathValue>>> gg$dropDanglingOperator(List<Either<String, List<MathValue>>> symbols) {
    int n = symbols.size();
    while (n > 1 && symbols.get(n - 1).left().filter(Operator::isOperator).isPresent()) n--;
    if (n == symbols.size()) return symbols;
    synchronized (GG_SAID) {
      String key = "dangling:" + symbols;
      if (GG_SAID.size() < 64 && GG_SAID.add(key)) GG_LOG.info("Animation expression: operator with nothing after it dropped from {}", symbols);
    }
    return symbols.subList(0, n);
  }
}
