package com.niz.raftsurvival;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Right clicks on the blocks of an assembled ship, which the game cannot see by itself. */
public class ShipClicks {
    static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (!event.isUseItem() || player == null || player.isSpectator()) return;
        Vec3 eye = player.getEyePosition(), look = player.getViewVector(1);
        double limit = player.blockInteractionRange();
        if (minecraft.hitResult != null && minecraft.hitResult.getType() != HitResult.Type.MISS) {
            limit = Math.min(limit, minecraft.hitResult.getLocation().distanceTo(eye));
        }
        for (ShipEntity ship : ShipEntity.on(player.level())) {
            var block = ship.pick(eye, look, limit);
            if (block == null || !ship.usable(block)) continue;
            PacketDistributor.sendToServer(new ShipUsePayload(ship.getId(), block.asLong(), player.isShiftKeyDown()));
            player.swing(InteractionHand.MAIN_HAND);
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
    }
}
