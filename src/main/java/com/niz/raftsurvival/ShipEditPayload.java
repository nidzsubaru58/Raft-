package com.niz.raftsurvival;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/** Client to server: place a block against a face of an assembled ship's block, or break that block. */
public record ShipEditPayload(int ship, long block, int face, boolean remove) implements CustomPacketPayload {
    public static final Type<ShipEditPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(RaftSurvival.MODID, "ship_edit"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShipEditPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ShipEditPayload::ship, ByteBufCodecs.VAR_LONG, ShipEditPayload::block,
            ByteBufCodecs.VAR_INT, ShipEditPayload::face, ByteBufCodecs.BOOL, ShipEditPayload::remove,
            ShipEditPayload::new);

    @Override
    public Type<ShipEditPayload> type() { return TYPE; }

    void handle(Player player) {
        if (!(player.level().getEntity(ship) instanceof ShipEntity target)) return;
        if (remove) target.breakBlock(player, BlockPos.of(block));
        else target.placeBlock(player, BlockPos.of(block), Direction.from3DDataValue(face));
    }
}
