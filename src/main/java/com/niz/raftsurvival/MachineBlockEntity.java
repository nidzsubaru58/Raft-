package com.niz.raftsurvival;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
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
                if (nearWater()) {
                    insert(items, catchFrom(level.random));
                    setChanged();
                    effect(ParticleTypes.SPLASH);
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
                if (charge > 0) effect(ParticleTypes.SMOKE);
                setChanged();
            }
            case CARGO_CRATE -> { }
            case GRILL -> grill();
        }
    }

    private static boolean grillable(ItemStack s) {
        return s.is(Items.COD) || s.is(Items.SALMON) || s.is(RaftSurvival.SCRAP.get());
    }

    /** Cooks fish or melts scrap. One coal does eight jobs, one driftwood does one. */
    private void grill() {
        if (!has(MachineBlockEntity::grillable)) return;
        if (charge <= 0) {
            if (burnCoal()) charge = 8;
            else if (burn(RaftSurvival.DRIFTWOOD.get())) charge = 1;
            else return;
        }
        charge--;
        if (!convert(Items.COD, new ItemStack(Items.COOKED_COD))
                && !convert(Items.SALMON, new ItemStack(Items.COOKED_SALMON))) {
            convert(RaftSurvival.SCRAP.get(), new ItemStack(Items.IRON_NUGGET, 3));
        }
        effect(ParticleTypes.FLAME);
        setChanged();
    }

    private boolean burn(net.minecraft.world.item.Item fuel) {
        for (ItemStack stack : items) {
            if (stack.is(fuel)) {
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }

    /** Water within two blocks sideways and up to two below, so a net on deck reaches the sea. */
    private boolean nearWater() {
        BlockPos from = worldPosition, to = worldPosition;
        if (getBlockState().getBlock() instanceof FishingNetBlock) { // search around all four parts
            from = FishingNetBlock.origin(worldPosition, getBlockState());
            to = from.offset(1, 0, 1);
        }
        for (BlockPos p : BlockPos.betweenClosed(from.offset(-2, -2, -2), to.offset(2, 0, 2))) {
            if (level.getFluidState(p).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    private void effect(ParticleOptions particle) {
        if (level instanceof ServerLevel server) {
            server.sendParticles(particle, worldPosition.getX() + 0.5, worldPosition.getY() + 1.0,
                    worldPosition.getZ() + 0.5, 6, 0.25, 0.1, 0.25, 0.01);
        }
    }

    private boolean has(java.util.function.Predicate<ItemStack> wanted) {
        return items.stream().anyMatch(wanted);
    }

    /** Tells the player why the machine is, or is not, working. */
    String status() {
        return switch (kind()) {
            case FISHING_NET -> nearWater() ? "Jaring: menangkap tiap 10 saat" : "Jaring: letak dekat air (maksimum 2 blok)";
            case RAIN_COLLECTOR -> !has(s -> s.is(Items.GLASS_BOTTLE)) ? "Takung hujan: masukkan Glass Bottle"
                    : level.isRainingAt(worldPosition.above()) ? "Takung hujan: sedang mengisi" : "Takung hujan: tunggu hujan";
            case WATER_PURIFIER -> !has(MachineBlockEntity::isWaterBottle) ? "Penapis: masukkan Water Bottle"
                    : hasPower() ? "Penapis: sedang menapis" : "Penapis: perlu coal atau Generator di sebelah";
            case DRYING_RACK -> has(s -> s.is(Items.COD) || s.is(Items.SALMON) || s.is(Items.KELP))
                    ? "Rak: sedang mengering" : "Rak: masukkan ikan mentah atau kelp";
            case GENERATOR -> charge > 0 || has(EngineMenu::isCoal) ? "Generator: hidup" : "Generator: masukkan coal";
            case CARGO_CRATE -> "Cargo Crate";
            case GRILL -> !has(MachineBlockEntity::grillable) ? "Grill: masukkan ikan mentah atau Scrap Metal"
                    : charge > 0 || has(EngineMenu::isCoal) || has(s -> s.is(RaftSurvival.DRIFTWOOD.get()))
                    ? "Grill: sedang memasak" : "Grill: perlu coal atau Driftwood";
        };
    }

    private boolean hasPower() {
        if (has(EngineMenu::isCoal)) return true;
        for (Direction d : Direction.values()) {
            if (level.getBlockEntity(worldPosition.relative(d)) instanceof MachineBlockEntity other
                    && other.kind() == MachineKind.GENERATOR && other.charge > 0) return true;
        }
        return false;
    }

    /** Turns a water bottle into Fresh Water, powered by coal or a neighbouring generator. */
    private void purify() {
        for (int slot = 0; slot < items.size(); slot++) {
            if (!isWaterBottle(items.get(slot))) continue;
            if (!usePower()) return;
            items.get(slot).shrink(1);
            effect(ParticleTypes.BUBBLE_POP);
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
