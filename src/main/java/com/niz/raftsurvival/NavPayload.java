package com.niz.raftsurvival;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: a place was sighted, to be marked on the compass. */
public record NavPayload(boolean wreck, long at) implements CustomPacketPayload {
    public static final Type<NavPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(RaftSurvival.MODID, "nav"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NavPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, NavPayload::wreck, ByteBufCodecs.VAR_LONG, NavPayload::at, NavPayload::new);

    // the last places sighted, read by the HUD
    static volatile BlockPos island, sunkShip;

    @Override
    public Type<NavPayload> type() { return TYPE; }

    void receive() {
        if (wreck) sunkShip = BlockPos.of(at);
        else island = BlockPos.of(at);
    }
}
