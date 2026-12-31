package com.niz.raftsurvival;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;

/** Shows the guide in the vanilla book screen. Client only. */
final class GuideScreen {
    private GuideScreen() {}

    static void open() {
        Minecraft.getInstance().setScreen(new BookViewScreen(new BookViewScreen.BookAccess(
                Guide.PAGES.stream().<Component>map(Component::literal).toList())));
    }
}
