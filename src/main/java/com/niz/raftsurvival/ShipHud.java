package com.niz.raftsurvival;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Dashboard shown while at the wheel. */
public final class ShipHud {
    private static final String[] POINTS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

    private ShipHud() {}

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !(mc.player.getVehicle() instanceof ShipEntity ship)) return;
        double speed = Math.hypot(ship.getX() - ship.xo, ship.getZ() - ship.zo) * 20;
        int heading = Mth.floor(Mth.positiveModulo(ship.getYRot() + 22.5F, 360) / 45) % 8;
        float storm = mc.level.getThunderLevel(1.0F);
        String[] lines = {
                String.format("Speed: %.1f blok/s", speed),
                "Kompas: " + POINTS[heading] + " (" + Mth.floor(Mth.positiveModulo(ship.getYRot(), 360)) + ")",
                "XYZ: " + Mth.floor(ship.getX()) + " " + Mth.floor(ship.getY()) + " " + Mth.floor(ship.getZ()),
                "Oil: " + ship.oil() + "  Coal: " + ship.coal(),
                "Hull: " + Math.round(100 - ship.damage()) + "%",
                "Enjin: " + (ship.overheated() ? "TERLALU PANAS" : "panas " + Math.round(ship.heat()) + "%"),
                ship.isAnchored() ? "Anchor: diturunkan" : storm > 0.2F ? "RIBUT! Ombak kuat" : "Laut tenang"
        };
        g.fill(4, 4, 134, 8 + lines.length * 11, 0x90000000);
        for (int i = 0; i < lines.length; i++) g.drawString(mc.font, lines[i], 8, 8 + i * 11, 0xFFFFFF);
    }
}
