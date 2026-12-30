package com.niz.raftsurvival;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public class HelmMenu extends AbstractContainerMenu {
    public static final int ASSEMBLE = 0, DISASSEMBLE = 1, ALIGN = 2, ANCHOR = 3;
    private final BlockPos wheel;
    private final ShipEntity ship;
    // blocks, floaters, oil, sailing, coal, propellers
    private final ContainerData data;

    public HelmMenu(int id, Inventory inventory) {
        this(id, null, null, new SimpleContainerData(10));
    }

    private HelmMenu(int id, BlockPos wheel, ShipEntity ship, ContainerData data) {
        super(RaftSurvival.HELM.get(), id);
        this.wheel = wheel;
        this.ship = ship;
        this.data = data;
        addDataSlots(data);
    }

    public static void open(Player player, BlockPos wheel, ShipEntity ship) {
        if (!(player.level() instanceof ServerLevel level)) return;
        SimpleContainerData data = new SimpleContainerData(10);
        List<BlockState> states = new ArrayList<>();
        List<CompoundTag> engines = new ArrayList<>();
        if (ship != null) {
            states.addAll(ship.blocks().values());
            ship.blockData().forEach((pos, tag) -> {
                if (ship.blocks().get(pos).getBlock() instanceof EngineBlock) engines.add(tag);
            });
            data.set(3, 1);
            data.set(8, Math.round(ship.damage()));
            data.set(7, ship.isAnchored() ? 1 : 0);
            data.set(9, ship.leaks());
        } else {
            data.set(8, level.getBlockState(wheel).getValue(SteeringWheelBlock.DAMAGE) * 10);
            data.set(9, level.getBlockState(wheel).getValue(SteeringWheelBlock.LEAKS));
            Set<BlockPos> found = Ships.scan(level, wheel);
            if (found != null) {
                for (BlockPos p : found) {
                    states.add(level.getBlockState(p));
                    if (level.getBlockEntity(p) instanceof EngineBlockEntity engine) {
                        engines.add(engine.saveWithFullMetadata(level.registryAccess()));
                    }
                }
            }
        }
        for (BlockState s : states) {
            data.set(0, data.get(0) + 1);
            if (s.is(RaftSurvival.FLOATER.get())) data.set(1, data.get(1) + 1);
            if (s.is(RaftSurvival.ANCHOR.get())) data.set(6, 1);
            if (s.getBlock() instanceof PropellerBlock) data.set(5, data.get(5) + 1);
        }
        for (CompoundTag tag : engines) {
            NonNullList<ItemStack> fuel = NonNullList.withSize(2, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(tag, fuel, level.registryAccess());
            data.set(2, Math.min(data.get(2) + fuel.get(0).getCount(), 30000));
            data.set(4, Math.min(data.get(4) + fuel.get(1).getCount(), 30000));
        }
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new HelmMenu(id, wheel, ship, data),
                Component.literal("Ship Helm")));
    }

    public int blocks() { return data.get(0); }
    public int floaters() { return data.get(1); }
    public int oil() { return data.get(2); }
    public boolean sailing() { return data.get(3) == 1; }
    public int coal() { return data.get(4); }
    public int propellers() { return data.get(5); }
    public boolean hasAnchor() { return data.get(6) == 1; }
    public int hull() { return 100 - data.get(8); }
    public int leaks() { return data.get(9); }
    public boolean anchored() { return data.get(7) == 1; }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (!(player.level() instanceof ServerLevel level)) return false;
        if (button == ASSEMBLE && ship == null) {
            player.closeContainer();
            Ships.useWheel(level, wheel, player);
            return true;
        }
        if (button == DISASSEMBLE && ship != null) {
            player.closeContainer();
            ship.disassemble();
            return true;
        }
        if (button == ANCHOR && ship != null) {
            player.closeContainer();
            ship.toggleAnchor();
            return true;
        }
        if (button == ALIGN && ship != null) {
            player.closeContainer();
            ship.align();
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        if (ship != null) return !ship.isRemoved();
        if (wheel == null) return true;
        return player.level().getBlockState(wheel).is(RaftSurvival.WHEEL.get())
                && player.distanceToSqr(wheel.getCenter()) < 64;
    }
}
