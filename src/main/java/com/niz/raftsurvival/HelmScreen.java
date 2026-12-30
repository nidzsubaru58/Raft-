package com.niz.raftsurvival;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class HelmScreen extends AbstractContainerScreen<HelmMenu> {
    private Button assemble, align, anchor, disassemble;

    public HelmScreen(HelmMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 178;
    }

    @Override
    protected void init() {
        super.init();
        assemble = button("Assemble", 86, () -> send(HelmMenu.ASSEMBLE));
        align = button("Align", 108, () -> send(HelmMenu.ALIGN));
        anchor = button("Anchor", 130, () -> send(HelmMenu.ANCHOR));
        disassemble = button("Disassemble", 152, () -> send(HelmMenu.DISASSEMBLE));
        refresh();
    }

    private Button button(String text, int y, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(text), b -> action.run())
                .bounds(leftPos + 8, topPos + y, 160, 20).build());
    }

    private void send(int id) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    private void refresh() {
        assemble.active = !menu.sailing() && menu.blocks() > 0;
        align.active = menu.sailing();
        disassemble.active = menu.sailing();
        anchor.active = menu.sailing() && menu.hasAnchor();
        anchor.setMessage(Component.literal(menu.anchored() ? "Angkat Anchor" : "Turunkan Anchor"));
    }

    @Override
    protected void containerTick() {
        refresh();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        // wooden frame with brass corners
        g.fill(x - 4, y - 4, x + imageWidth + 4, y + imageHeight + 4, 0xFF2E1B0E);
        g.fill(x - 2, y - 2, x + imageWidth + 2, y + imageHeight + 2, 0xFF8A5A2B);
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF5B3A1E);
        for (int cx : new int[] {x - 4, x + imageWidth - 2}) {
            for (int cy : new int[] {y - 4, y + imageHeight - 2}) g.fill(cx, cy, cx + 6, cy + 6, 0xFFD4A937);
        }
        for (int i = 0; i < 4; i++) g.fill(x + 8, y + 18 + i * 13, x + 168, y + 30 + i * 13, 0xFF24150A);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, (imageWidth - font.width(title)) / 2, 6, 0xF2D58A, false);
        int blocks = menu.blocks();
        String[] lines = {
                blocks == 0 ? "Blok: terlalu besar / kena daratan" : "Blok: " + blocks + "/30000",
                "Floater: " + menu.floaters() + "/" + Ships.floatersNeeded(blocks),
                "Oil: " + menu.oil() + "  Coal: " + menu.coal() + "  Prop: " + menu.propellers(),
                (menu.sailing() ? "Berlayar" : "Berlabuh") + "  Hull: " + menu.hull() + "%" + (menu.leaks() > 0 ? "  Bocor: " + menu.leaks() : "")
        };
        for (int i = 0; i < lines.length; i++) g.drawString(font, lines[i], 12, 20 + i * 13, 0xF0E6D2, false);
    }
}
