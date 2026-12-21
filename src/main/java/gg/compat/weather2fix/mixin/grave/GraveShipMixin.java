package gg.compat.weather2fix.mixin.grave;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import de.maxhenkel.gravestone.corelib.death.PlayerDeathEvent;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A player who dies on a Sable ship (an airship or a sailing ship) got a grave in the world below the ship: on the
 * ground or the sea floor, or nowhere near where they died once the ship had moved on. Gravestone now looks for the
 * grave's spot on the ship itself, so the grave rides along with it.
 * Same idea as the "Gravestone and Sable Compatibility Patch" by dactyl (MIT); not applied when that mod is installed.
 */
@Pseudo
@Mixin(targets = "de.maxhenkel.gravestone.events.DeathEvents", remap = false)
public abstract class GraveShipMixin {
  @Unique private static final Logger GG_LOG = LoggerFactory.getLogger("gg_compat_fixes");
  @Unique private static boolean gg$failedOnce;

  @WrapOperation(method = "playerDeath", remap = false, at = @At(value = "INVOKE", remap = false,
      target = "Lde/maxhenkel/gravestone/GraveUtils;getGraveStoneLocation(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/BlockPos;"))
  private BlockPos gg$graveOnShip(Level level, BlockPos pos, Operation<BlockPos> original, @Local(argsOnly = true) PlayerDeathEvent event) {
    try {
      ServerPlayer player = event.getPlayer();
      SubLevelAccess ship = player == null ? null : SableCompanion.INSTANCE.getTrackingOrVehicleSubLevel(player);
      if (ship != null) {
        Vec3 onShip = ship.logicalPose().transformPositionInverse(player.position());
        BlockPos shipPos = BlockPos.containing(onShip);
        GG_LOG.info("{} died on {}: the grave goes on board", player.getName().getString(), ship.getName() == null ? "an unnamed ship" : "ship '" + ship.getName() + "'");
        return original.call(level, shipPos);
      }
    } catch (Throwable t) {
      if (!gg$failedOnce) { gg$failedOnce = true; GG_LOG.warn("Could not place a grave on a ship; using the normal spot", t); }
    }
    return original.call(level, pos);
  }
}
