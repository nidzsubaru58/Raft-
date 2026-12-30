package com.niz.raftsurvival;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/** Dashboard shown while at the wheel: compass strip on top, gauges on the left. */
public final class ShipHud {
    private static final String[] POINTS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
    private static final float TOP_SPEED = 14.0F;   // blocks per second at the 0.7 cap

    private ShipHud() {}

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !(mc.player.getVehicle() instanceof ShipEntity ship)) return;
        compass(g, mc, ship);
        gauges(g, mc.font, ship);
        float storm = mc.level.getThunderLevel(1.0F);
        if (storm > 0.2F) g.drawCenteredString(mc.font, "RIBUT! Ombak kuat", g.guiWidth() / 2, 34, 0xFFFF6655);
    }

    /** 0 is north, 90 is east. */
    private static float bearing(double dx, double dz) {
        return (float) Mth.positiveModulo(Math.toDegrees(Math.atan2(dx, -dz)), 360.0);
    }

    private static void compass(GuiGraphics g, Minecraft mc, ShipEntity ship) {
        float heading = Mth.positiveModulo(ship.getYRot() + 180.0F, 360.0F);
        int middle = g.guiWidth() / 2, half = 80;
        g.fill(middle - half, 4, middle + half, 30, 0xA0101820);
        for (int i = 0; i < 8; i++) {
            float off = Mth.wrapDegrees(i * 45 - heading);
            if (Math.abs(off) > 75) continue;
            g.drawCenteredString(mc.font, POINTS[i], middle + Math.round(off), 8, i == 0 ? 0xFFFF5555 : 0xFFFFFFFF);
        }
        // yellow mark: the way home to the world spawn
        BlockPos home = mc.level.getSharedSpawnPos();
        double dx = home.getX() + 0.5 - ship.getX(), dz = home.getZ() + 0.5 - ship.getZ();
        float off = Mth.clamp(Mth.wrapDegrees(bearing(dx, dz) - heading), -75, 75);
        g.fill(middle + Math.round(off) - 2, 18, middle + Math.round(off) + 2, 21, 0xFFFFD84A);
        g.fill(middle, 4, middle + 1, 7, 0xFFFFFFFF);
        g.drawCenteredString(mc.font, Math.round(heading) + "\u00B0   Rumah " + Math.round(Math.hypot(dx, dz)) + "m",
                middle, 22, 0xFFBFD8E8);
    }

    private static void gauges(GuiGraphics g, Font font, ShipEntity ship) {
        g.fill(4, 4, 132, 98, 0xA0101820);
        bar(g, font, 8, String.format("Speed %.1f blok/s", ship.hudSpeed), ship.hudSpeed / TOP_SPEED, 0xFF4FC3F7);
        float hull = 100 - ship.damage();
        bar(g, font, 25, "Hull " + Math.round(hull) + "%", hull / 100, hull > 40 ? 0xFF66BB6A : 0xFFEF5350);
        bar(g, font, 42, ship.overheated() ? "Enjin TERLALU PANAS" : "Panas " + Math.round(ship.heat()) + "%",
                ship.heat() / 100, ship.heat() > 75 ? 0xFFEF5350 : 0xFFFFA726);
        g.drawString(font, "Oil " + ship.oil() + "  Coal " + ship.coal(), 8, 60, 0xFFFFFFFF);
        g.drawString(font, "Baki jarak " + ship.range() + " blok", 8, 71, ship.range() > 0 ? 0xFFFFFFFF : 0xFFEF5350);
        g.drawString(font, "XYZ " + Mth.floor(ship.getX()) + " " + Mth.floor(ship.getY()) + " " + Mth.floor(ship.getZ()),
                8, 82, 0xFFBFD8E8);
        if (ship.isAnchored()) {
            g.fill(4, 100, 132, 112, 0xC0806000);
            g.drawString(font, "ANCHOR DITURUNKAN", 8, 102, 0xFFFFFFFF);
        }
    }

    private static void bar(GuiGraphics g, Font font, int y, String label, float part, int color) {
        g.drawString(font, label, 8, y, 0xFFFFFFFF);
        g.fill(8, y + 10, 128, y + 14, 0xFF26303A);
        g.fill(8, y + 10, 8 + Math.round(120 * Mth.clamp(part, 0, 1)), y + 14, color);
    }
}
