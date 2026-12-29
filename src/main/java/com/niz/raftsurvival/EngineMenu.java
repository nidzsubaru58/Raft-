package com.niz.raftsurvival;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class EngineMenu extends AbstractContainerMenu {
    private final Container engine;

    public EngineMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(2));
    }

    public EngineMenu(int id, Inventory inventory, Container engine) {
        super(RaftSurvival.ENGINE_MENU.get(), id);
        this.engine = engine;
        addSlot(new Slot(engine, 0, 80, 20) {
            @Override
            public boolean mayPlace(ItemStack stack) { return isOil(stack); }
        });
        addSlot(new Slot(engine, 1, 80, 52) {
            @Override
            public boolean mayPlace(ItemStack stack) { return isCoal(stack); }
        });
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, 142));
    }

    static boolean isOil(ItemStack stack) { return stack.is(RaftSurvival.OIL.get()); }

    static boolean isCoal(ItemStack stack) { return stack.is(Items.COAL) || stack.is(Items.CHARCOAL); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < 2) {
            if (!moveItemStackTo(stack, 2, slots.size(), true)) return ItemStack.EMPTY;
        } else if (isOil(stack)) {
            if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
        } else if (isCoal(stack)) {
            if (!moveItemStackTo(stack, 1, 2, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) { return engine.stillValid(player); }
}
