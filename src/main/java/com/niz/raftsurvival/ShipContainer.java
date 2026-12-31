package com.niz.raftsurvival;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;

/** A chest, machine or engine tank on an assembled ship. */
public class ShipContainer extends SimpleContainer {
    private final ShipEntity ship;
    private final BlockPos rel;
    private boolean loading, gone;

    ShipContainer(ShipEntity ship, BlockPos rel, int size) {
        super(size);
        this.ship = ship;
        this.rel = rel;
        reload();
    }

    /** Reads the stored items again, after the ship itself used some. */
    void reload() {
        CompoundTag tag = ship.blockData().get(rel);
        NonNullList<net.minecraft.world.item.ItemStack> items =
                NonNullList.withSize(getContainerSize(), net.minecraft.world.item.ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, ship.level().registryAccess());
        loading = true;
        for (int i = 0; i < items.size(); i++) setItem(i, items.get(i));
        loading = false;
    }

    /** The block was broken off: empty the open menu and never write back. */
    void detach() {
        gone = true;
        clearContent();
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (loading || gone || ship.isRemoved()) return;
        CompoundTag tag = ship.blockData().get(rel);
        tag.remove("Items");
        ContainerHelper.saveAllItems(tag, getItems(), ship.level().registryAccess());
    }

    @Override
    public boolean stillValid(Player player) {
        return !gone && !ship.isRemoved() && player.distanceToSqr(ship.toWorld(rel.getX(), rel.getY() + 0.5, rel.getZ())) < 64;
    }
}
