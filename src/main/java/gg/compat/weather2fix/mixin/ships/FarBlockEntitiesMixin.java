package gg.compat.weather2fix.mixin.ships;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.render.dispatcher.SubLevelRenderDispatcher;
import dev.ryanhcode.sable.sublevel.render.dispatcher.VanillaSubLevelRenderDispatcher;
import gg.compat.weather2fix.ships.FarShipsSettings;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The cogs, shafts, beds and chests of a ship are drawn one by one, every frame. SSRD draws them up to 2048 blocks away, which
 * cost two thirds of the frame time with 16 ships in view. On far ships (FarShipsSettings) only the large ones are drawn; the hull,
 * envelopes and anything a bearing turns are drawn in other ways and stay.
 */
@Mixin(value = VanillaSubLevelRenderDispatcher.class, remap = false)
abstract class FarBlockEntitiesMixin {
  @Unique private static final Set<String> gg$LARGE = Set.of("aeronauticswinds:windcatcher", "aeronauticswinds:rudder",
      "aeronauticswinds:rudder_blade", "offroad:wheel_mount", "aeronautics:andesite_propeller", "aeronautics:wooden_propeller",
      "aeronautics:smart_propeller", "create_submarine:submarine_propeller", "create:water_wheel", "create:large_water_wheel");
  @Unique private static final Map<BlockEntityType<?>, Boolean> gg$isLarge = new IdentityHashMap<>(); // render thread only

  @WrapOperation(method = "renderBlockEntities", remap = false, at = @At(value = "INVOKE", remap = false,
      target = "Ldev/ryanhcode/sable/sublevel/render/dispatcher/SubLevelRenderDispatcher$BlockEntityRenderer;renderBlockEntities(Ljava/util/Collection;Lcom/mojang/blaze3d/vertex/PoseStack;FDDD)V"))
  private void gg$largePartsOnly(SubLevelRenderDispatcher.BlockEntityRenderer renderer, Collection<BlockEntity> all, PoseStack pose,
      float partialTick, double ox, double oy, double oz, Operation<Void> draw, @Local(argsOnly = true, ordinal = 0) double x,
      @Local(argsOnly = true, ordinal = 1) double y, @Local(argsOnly = true, ordinal = 2) double z, @Local ClientSubLevel ship) {
    if (!all.isEmpty() && gg$isFar(ship.boundingBox(), x, y, z)) {
      List<BlockEntity> large = new ArrayList<>();
      for (BlockEntity part : all) if (gg$isLarge.computeIfAbsent(part.getType(), type -> gg$LARGE.contains(String.valueOf(BlockEntityType.getKey(type))))) large.add(part);
      if (large.isEmpty()) return;
      all = large;
    }
    draw.call(renderer, all, pose, partialTick, ox, oy, oz);
  }

  @Unique
  private static boolean gg$isFar(BoundingBox3dc b, double x, double y, double z) {
    double dx = Math.max(Math.max(b.minX() - x, x - b.maxX()), 0);
    double dy = Math.max(Math.max(b.minY() - y, y - b.maxY()), 0);
    double dz = Math.max(Math.max(b.minZ() - z, z - b.maxZ()), 0);
    double max = FarShipsSettings.smallPartsDistance();
    return dx * dx + dy * dy + dz * dz > max * max;
  }
}
