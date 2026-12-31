package com.niz.raftsurvival;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;

/** Server to client: one block of an assembled ship changed; air means it is gone. */
public record ShipBlockPayload(int ship, long block, int state) implements CustomPacketPayload {
    public static final Type<ShipBlockPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(RaftSurvival.MODID, "ship_block"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShipBlockPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ShipBlockPayload::ship, ByteBufCodecs.VAR_LONG, ShipBlockPayload::block,
            ByteBufCodecs.VAR_INT, ShipBlockPayload::state, ShipBlockPayload::new);

    @Override
    public Type<ShipBlockPayload> type() { return TYPE; }

    void apply(Player player) {
        if (player.level().getEntity(ship) instanceof ShipEntity target) {
            target.change(BlockPos.of(block), Block.stateById(state));
        }
    }
}
