package com.niz.raftsurvival;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/** Client to server: a block on an assembled ship was right clicked. */
public record ShipUsePayload(int ship, long block, boolean sneak) implements CustomPacketPayload {
    public static final Type<ShipUsePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(RaftSurvival.MODID, "ship_use"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShipUsePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ShipUsePayload::ship, ByteBufCodecs.VAR_LONG, ShipUsePayload::block,
            ByteBufCodecs.BOOL, ShipUsePayload::sneak, ShipUsePayload::new);

    @Override
    public Type<ShipUsePayload> type() { return TYPE; }

    void handle(Player player) {
        if (player.level().getEntity(ship) instanceof ShipEntity target) target.use(player, BlockPos.of(block), sneak);
    }
}
