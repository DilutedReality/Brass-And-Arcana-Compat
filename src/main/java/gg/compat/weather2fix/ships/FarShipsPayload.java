package gg.compat.weather2fix.ships;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Never sent. That a player's game knows this message tells the server that it draws far ships cheaply (FarBlockEntitiesMixin,
 * since 2.7.3). An older file would lose most of its frame rate, so for those players ships are stored as before.
 */
public record FarShipsPayload() implements CustomPacketPayload {
  public static final Type<FarShipsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("gg_compat_fixes", "far_ships"));
  public static final StreamCodec<ByteBuf, FarShipsPayload> CODEC = StreamCodec.unit(new FarShipsPayload());

  @Override
  public Type<? extends CustomPacketPayload> type() {
    return TYPE;
  }
}
