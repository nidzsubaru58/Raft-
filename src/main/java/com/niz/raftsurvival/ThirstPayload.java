package com.niz.raftsurvival;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: the water level, or -1 to hide the bar. */
public record ThirstPayload(int value) implements CustomPacketPayload {
    public static final Type<ThirstPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(RaftSurvival.MODID, "thirst"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ThirstPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.INT, ThirstPayload::value, ThirstPayload::new);

    // last value received, read by the HUD
    static volatile int client = -1;

    @Override
    public Type<ThirstPayload> type() { return TYPE; }
}
