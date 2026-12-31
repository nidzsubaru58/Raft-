package com.niz.raftsurvival;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Clicks on the blocks of an assembled ship, which the game cannot see by itself. */
public class ShipClicks {
    static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || player.isSpectator() || event.getHand() != InteractionHand.MAIN_HAND) return;
        // Shift + left click breaks a block; plain left clicks are left alone so nothing comes off by accident
        boolean breaking = event.isAttack() && player.isShiftKeyDown();
        if (!event.isUseItem() && !breaking) return;
        Vec3 eye = player.getEyePosition(), look = player.getViewVector(1);
        double limit = player.blockInteractionRange();
        if (minecraft.hitResult != null && minecraft.hitResult.getType() != HitResult.Type.MISS) {
            limit = Math.min(limit, minecraft.hitResult.getLocation().distanceTo(eye));
        }
        for (ShipEntity ship : ShipEntity.on(player.level())) {
            var block = ship.pick(eye, look, limit);
            if (block == null) continue;
            var held = player.getMainHandItem().getItem();
            // Shift with a block in hand builds against a chest or engine instead of opening it
            boolean building = held instanceof BlockItem && !ship.blocks().get(block).is(RaftSurvival.WHEEL.get())
                    && (player.isShiftKeyDown() || !ship.usable(block));
            if (breaking) {
                PacketDistributor.sendToServer(new ShipEditPayload(ship.getId(), block.asLong(), 0, true));
            } else if (building) {
                Direction face = ship.face(eye, look, limit, block);
                PacketDistributor.sendToServer(
                        new ShipEditPayload(ship.getId(), block.asLong(), face.get3DDataValue(), false));
            } else if (ship.usable(block)) {
                PacketDistributor.sendToServer(new ShipUsePayload(ship.getId(), block.asLong(), player.isShiftKeyDown()));
            } else {
                continue;
            }
            player.swing(InteractionHand.MAIN_HAND);
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
    }
}
