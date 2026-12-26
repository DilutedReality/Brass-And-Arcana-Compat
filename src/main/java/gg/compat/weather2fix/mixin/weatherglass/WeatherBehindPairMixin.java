package gg.compat.weather2fix.mixin.weatherglass;

import gg.compat.weather2fix.WeatherGlassDepth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps Weather Glass's depth swap around the rain a pair, see {@link WeatherGlassDepth}. */
@Pseudo
@Mixin(targets = "com.duffopuffo.weatherglass.client.WeatherBehind", remap = false)
public abstract class WeatherBehindPairMixin {
  @Shadow(remap = false) private static boolean kept;

  @Inject(method = "beforeTranslucent", at = @At("HEAD"), remap = false)
  private static void gg$water(CallbackInfo ci) {
    WeatherGlassDepth.beforeWater();
  }

  @Inject(method = "beforeWeather", at = @At("HEAD"), cancellable = true, remap = false)
  private static void gg$onlyForTheWorld(CallbackInfo ci) {
    if (!WeatherGlassDepth.maySwap()) ci.cancel();
  }

  @Inject(method = "beforeWeather", at = @At("TAIL"), remap = false)
  private static void gg$swapped(CallbackInfo ci) {
    WeatherGlassDepth.didSwap(kept);
  }

  @Inject(method = "afterWeather", at = @At("HEAD"), cancellable = true, remap = false)
  private static void gg$onlyAfterASwap(CallbackInfo ci) {
    if (!WeatherGlassDepth.mayPutBack()) ci.cancel();
  }
}
