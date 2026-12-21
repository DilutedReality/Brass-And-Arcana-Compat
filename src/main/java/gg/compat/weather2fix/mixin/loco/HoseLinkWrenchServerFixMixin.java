package gg.compat.weather2fix.mixin.loco;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Loconautics 0.1.1BETA bug: its hose-wrench right-click handler runs on the server for EVERY block click and calls
 * SteelCableHover.isWrench, which lives in a client-only class (it uses LocalPlayer). On a dedicated server that throws,
 * the click packet is dropped, and no block can be used (doors, chests, crafting tables...). Same check, server-safe.
 */
@Pseudo
@Mixin(targets = "com.lycoris.loconautics.content.hose.link.HoseLinkWrench", remap = false)
public abstract class HoseLinkWrenchServerFixMixin {

  @Unique private static final ResourceLocation GG$WRENCH = ResourceLocation.fromNamespaceAndPath("create", "wrench");

  @Redirect(method = "onRightClickBlock", at = @At(value = "INVOKE",
      target = "Lcom/lycoris/loconautics/content/steelcable/SteelCableHover;isWrench(Lnet/minecraft/world/item/ItemStack;)Z"))
  private static boolean gg$isWrench(ItemStack stack) {
    return !stack.isEmpty() && GG$WRENCH.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
  }
}
