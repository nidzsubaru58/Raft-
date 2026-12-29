package com.niz.raftsurvival;

import java.util.Set;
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
    public static final int ASSEMBLE = 0, DISASSEMBLE = 1;
    private final BlockPos wheel;
    private final ShipEntity ship;
    // blocks, floaters, oil, sailing
    private final ContainerData data;

    public HelmMenu(int id, Inventory inventory) {
        this(id, null, null, new SimpleContainerData(4));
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
        SimpleContainerData data = new SimpleContainerData(4);
        Iterable<BlockState> states = null;
        if (ship != null) {
            states = ship.blocks().values();
            data.set(3, 1);
        } else {
            Set<BlockPos> found = Ships.scan(level, wheel);
            if (found != null) states = found.stream().map(level::getBlockState).toList();
        }
        if (states != null) {
            for (BlockState s : states) {
                data.set(0, data.get(0) + 1);
                if (s.is(RaftSurvival.FLOATER.get())) data.set(1, data.get(1) + 1);
                if (s.is(RaftSurvival.ENGINE.get())) data.set(2, data.get(2) + s.getValue(EngineBlock.FUEL));
            }
        }
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new HelmMenu(id, wheel, ship, data),
                Component.literal("Ship Helm")));
    }

    public int blocks() { return data.get(0); }
    public int floaters() { return data.get(1); }
    public int oil() { return data.get(2); }
    public boolean sailing() { return data.get(3) == 1; }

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
