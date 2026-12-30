package com.niz.raftsurvival;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/** Client to server: the anchor key was pressed. */
public record AnchorPayload() implements CustomPacketPayload {
    public static final Type<AnchorPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(RaftSurvival.MODID, "anchor"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AnchorPayload> CODEC = StreamCodec.unit(new AnchorPayload());

    @Override
    public Type<AnchorPayload> type() { return TYPE; }

    /** Only the person at the wheel may work the anchor. */
    static void handle(Player player) {
        if (!(player.getVehicle() instanceof ShipEntity ship) || !ship.isDriver(player)) return;
        if (!ship.hasAnchor()) {
            player.displayClientMessage(Component.literal("Kapal ni tiada Anchor"), true);
            return;
        }
        ship.toggleAnchor();
        player.displayClientMessage(Component.literal(ship.isAnchored() ? "Anchor diturunkan" : "Anchor diangkat"), true);
    }
}
