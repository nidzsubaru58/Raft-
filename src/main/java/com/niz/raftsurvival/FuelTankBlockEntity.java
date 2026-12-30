package com.niz.raftsurvival;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class FuelTankBlockEntity extends BaseContainerBlockEntity {
    private NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);

    public FuelTankBlockEntity(BlockPos pos, BlockState state) {
        super(RaftSurvival.TANK_ENTITY.get(), pos, state);
    }

    void feed() {
        for (BlockPos p : Pipes.reach(level::getBlockState, List.of(worldPosition))) {
            if (!(level.getBlockEntity(p) instanceof EngineBlockEntity engine)) continue;
            if (Pipes.feed(items, engine.getItems())) {
                engine.setChanged();
                setChanged();
            }
        }
    }

    @Override
    public int getContainerSize() { return 27; }

    @Override
    protected NonNullList<ItemStack> getItems() { return items; }

    @Override
    protected void setItems(NonNullList<ItemStack> list) { items = list; }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return EngineMenu.isOil(stack) || EngineMenu.isCoal(stack);
    }

    @Override
    protected Component getDefaultName() { return Component.translatable("block.raftsurvival.fuel_tank"); }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return ChestMenu.threeRows(id, inventory, this);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(27, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
    }
}
