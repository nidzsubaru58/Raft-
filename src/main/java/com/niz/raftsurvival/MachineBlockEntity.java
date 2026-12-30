package com.niz.raftsurvival;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class MachineBlockEntity extends BaseContainerBlockEntity {
    private static final int PERIOD = 200;
    private NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
    private int timer;
    private int charge;

    public MachineBlockEntity(BlockPos pos, BlockState state) {
        super(RaftSurvival.MACHINE_ENTITY.get(), pos, state);
    }

    private MachineKind kind() { return ((MachineBlock) getBlockState().getBlock()).kind; }

    void serverTick() {
        if (++timer < PERIOD) return;
        timer = 0;
        work();
    }

    /** One production step. */
    void work() {
        switch (kind()) {
            case FISHING_NET -> {
                for (Direction d : Direction.values()) {
                    if (d != Direction.UP && level.getFluidState(worldPosition.relative(d)).is(FluidTags.WATER)) {
                        insert(items, catchFrom(level.random));
                        setChanged();
                        break;
                    }
                }
            }
            case RAIN_COLLECTOR -> {
                if (level.isRainingAt(worldPosition.above()) && convert(Items.GLASS_BOTTLE,
                        PotionContents.createItemStack(Items.POTION, Potions.WATER))) setChanged();
            }
            case WATER_PURIFIER -> purify();
            case DRYING_RACK -> {
                if (convert(Items.COD, new ItemStack(Items.COOKED_COD))
                        || convert(Items.SALMON, new ItemStack(Items.COOKED_SALMON))
                        || convert(Items.KELP, new ItemStack(Items.DRIED_KELP))) setChanged();
            }
            case GENERATOR -> {
                if (charge <= 0 && burnCoal()) charge = 8;
                setChanged();
            }
            case CARGO_CRATE -> { }
        }
    }

    /** Turns a water bottle into Fresh Water, powered by coal or a neighbouring generator. */
    private void purify() {
        for (int slot = 0; slot < items.size(); slot++) {
            if (!isWaterBottle(items.get(slot))) continue;
            if (!usePower()) return;
            items.get(slot).shrink(1);
            insert(items, new ItemStack(RaftSurvival.FRESH_WATER.get()));
            setChanged();
            return;
        }
    }

    private static boolean isWaterBottle(ItemStack stack) {
        return stack.is(Items.POTION)
                && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER);
    }

    private boolean usePower() {
        for (Direction d : Direction.values()) {
            if (level.getBlockEntity(worldPosition.relative(d)) instanceof MachineBlockEntity other
                    && other.kind() == MachineKind.GENERATOR && other.charge > 0) {
                other.charge--;
                other.setChanged();
                return true;
            }
        }
        return burnCoal();
    }

    private boolean burnCoal() {
        for (ItemStack stack : items) {
            if (EngineMenu.isCoal(stack)) {
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }

    private boolean convert(net.minecraft.world.item.Item from, ItemStack to) {
        for (ItemStack stack : items) {
            if (!stack.is(from)) continue;
            stack.shrink(1);
            insert(items, to);
            return true;
        }
        return false;
    }

    static ItemStack catchFrom(RandomSource random) {
        List<ItemStack> table = List.of(new ItemStack(Items.COD), new ItemStack(Items.SALMON),
                new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.STICK), new ItemStack(Items.KELP),
                new ItemStack(Items.STRING));
        if (random.nextInt(25) == 0) return new ItemStack(Items.IRON_NUGGET, 3);
        return table.get(random.nextInt(table.size())).copy();
    }

    /** Stacks into the list; anything that does not fit is left behind. */
    static void insert(NonNullList<ItemStack> list, ItemStack stack) {
        for (ItemStack there : list) {
            if (stack.isEmpty()) return;
            if (!there.isEmpty() && ItemStack.isSameItemSameComponents(there, stack)) {
                int moved = Math.min(stack.getCount(), there.getMaxStackSize() - there.getCount());
                there.grow(moved);
                stack.shrink(moved);
            }
        }
        for (int i = 0; i < list.size() && !stack.isEmpty(); i++) {
            if (list.get(i).isEmpty()) {
                list.set(i, stack.copy());
                stack.setCount(0);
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
    protected Component getDefaultName() { return getBlockState().getBlock().getName(); }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return ChestMenu.threeRows(id, inventory, this);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(27, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        charge = tag.getInt("charge");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("charge", charge);
    }
}
