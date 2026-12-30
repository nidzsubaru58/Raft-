package com.niz.raftsurvival;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Ten droplets above the hunger bar. */
public final class ThirstHud {
    private ThirstHud() {}

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        int water = ThirstPayload.client;
        if (water < 0 || mc.options.hideGui || mc.gameMode == null || !mc.gameMode.canHurtPlayer()) return;
        int right = g.guiWidth() / 2 + 91;
        int y = g.guiHeight() - mc.gui.rightHeight;
        for (int i = 0; i < 10; i++) {
            int x = right - i * 8 - 9;
            int fill = water - i * 2;
            drop(g, x, y, 9, 0xFF26303A);
            if (fill > 0) drop(g, x, y, fill == 1 ? 4 : 9, 0xFF3FA9F5);
        }
        mc.gui.rightHeight += 10;
    }

    private static void drop(GuiGraphics g, int x, int y, int width, int color) {
        int[][] rows = {{4, 5}, {3, 6}, {3, 6}, {2, 7}, {1, 8}, {1, 8}, {1, 8}, {2, 7}, {3, 6}};
        for (int i = 0; i < rows.length; i++) {
            int end = Math.min(rows[i][1], width);
            if (end > rows[i][0]) g.fill(x + rows[i][0], y + i, x + end, y + i + 1, color);
        }
    }
}
