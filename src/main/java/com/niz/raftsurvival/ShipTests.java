package com.niz.raftsurvival;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(RaftSurvival.MODID)
@PrefixGameTestTemplate(false)
public class ShipTests {
    private static final BlockPos WHEEL = new BlockPos(8, 5, 8);

    private static Player assemble(GameTestHelper helper) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) helper.setBlock(WHEEL.offset(x, -1, z), Blocks.OAK_PLANKS);
        }
        helper.setBlock(WHEEL, RaftSurvival.WHEEL.get());
        helper.setBlock(WHEEL.offset(1, 0, 1), Blocks.CHEST);
        ((ChestBlockEntity) helper.getBlockEntity(WHEEL.offset(1, 0, 1))).setItem(0, new ItemStack(Items.DIAMOND, 5));
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        Ships.useWheel(helper.getLevel(), helper.absolutePos(WHEEL), player);
        return player;
    }

    private static ShipEntity ship(GameTestHelper helper) {
        var found = helper.getLevel().getEntitiesOfClass(ShipEntity.class,
                new AABB(helper.absolutePos(WHEEL)).inflate(7));
        helper.assertTrue(found.size() == 1, "expected one ship, found " + found.size());
        return found.get(0);
    }

    private static void assertChestKept(GameTestHelper helper) {
        for (BlockPos p : BlockPos.betweenClosed(WHEEL.offset(-5, -2, -5), WHEEL.offset(5, 3, 5))) {
            if (helper.getLevel().getBlockEntity(helper.absolutePos(p)) instanceof ChestBlockEntity chest
                    && chest.getItem(0).is(Items.DIAMOND) && chest.getItem(0).getCount() == 5) return;
        }
        helper.fail("chest contents were lost");
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void disassembleKeepsChest(GameTestHelper helper) {
        Player player = assemble(helper);
        helper.runAfterDelay(10, () -> ship(helper).disassemble());
        helper.runAfterDelay(20, () -> {
            assertChestKept(helper);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void blockedShipWaits(GameTestHelper helper) {
        Player player = assemble(helper);
        BlockPos from = WHEEL.offset(-5, -1, -5), to = WHEEL.offset(5, 3, 5);
        helper.runAfterDelay(10, () -> {
            BlockPos.betweenClosed(from, to).forEach(p -> helper.setBlock(p, Blocks.STONE));
            ship(helper).disassemble();
        });
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(ship(helper).isParked(), "ship should be parked");
            helper.assertEntityNotPresent(EntityType.ITEM);
            BlockPos.betweenClosed(from, to).forEach(p -> helper.setBlock(p, Blocks.AIR));
            ship(helper).disassemble();
            assertChestKept(helper);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void serverMovesShip(GameTestHelper helper) {
        Player player = assemble(helper);
        ship(helper).drive(player);
        double startZ = ship(helper).getZ(), startX = ship(helper).getX();
        helper.onEachTick(() -> player.zza = 1.0F);
        helper.runAfterDelay(40, () -> {
            ShipEntity ship = ship(helper);
            double moved = Math.abs(ship.getX() - startX) + Math.abs(ship.getZ() - startZ);
            helper.assertTrue(moved > 1.0, "ship did not move: " + moved);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anchorHoldsShip(GameTestHelper helper) {
        helper.setBlock(WHEEL.offset(-1, 0, -1), AnchorBlock.tie(RaftSurvival.ANCHOR.get().defaultBlockState(), new BlockPos(0, 0, 1)));
        Player player = assemble(helper);
        double startX = ship(helper).getX(), startZ = ship(helper).getZ();
        ship(helper).drive(player);
        ship(helper).toggleAnchor();
        helper.onEachTick(() -> player.zza = 1.0F);
        helper.runAfterDelay(30, () -> {
            ShipEntity ship = ship(helper);
            helper.assertTrue(ship.isAnchored(), "anchor was not set");
            helper.assertTrue(Math.abs(ship.getX() - startX) + Math.abs(ship.getZ() - startZ) < 0.01, "anchored ship moved");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void damageIsKeptAndRepaired(GameTestHelper helper) {
        Player player = assemble(helper);
        helper.runAfterDelay(5, () -> ship(helper).setDamage(30));
        helper.runAfterDelay(10, () -> ship(helper).disassemble());
        helper.runAfterDelay(20, () -> {
            for (BlockPos p : BlockPos.betweenClosed(WHEEL.offset(-4, -1, -4), WHEEL.offset(4, 3, 4))) {
                var state = helper.getBlockState(p);
                if (!state.is(RaftSurvival.WHEEL.get())) continue;
                helper.assertTrue(state.getValue(SteeringWheelBlock.DAMAGE) == 3, "damage was not saved");
                player.getInventory().add(new ItemStack(Items.OAK_PLANKS, 4));
                SteeringWheelBlock.repair(helper.getLevel(), helper.absolutePos(p), state, player);
                helper.assertTrue(helper.getBlockState(p).getValue(SteeringWheelBlock.DAMAGE) == 2, "repair failed");
                helper.succeed();
                return;
            }
            helper.fail("wheel not found");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void machinesProduce(GameTestHelper helper) {
        BlockPos rack = new BlockPos(3, 2, 3), purifier = new BlockPos(6, 2, 3);
        helper.setBlock(rack, RaftSurvival.MACHINES.get(MachineKind.DRYING_RACK.ordinal()).get());
        helper.setBlock(purifier, RaftSurvival.MACHINES.get(MachineKind.WATER_PURIFIER.ordinal()).get());
        MachineBlockEntity dry = (MachineBlockEntity) helper.getBlockEntity(rack);
        dry.setItem(0, new ItemStack(Items.COD));
        dry.work();
        helper.assertTrue(dry.getItem(0).is(Items.COOKED_COD), "cod was not dried");
        MachineBlockEntity water = (MachineBlockEntity) helper.getBlockEntity(purifier);
        water.setItem(0, PotionContents.createItemStack(Items.POTION, Potions.WATER));
        water.setItem(1, new ItemStack(Items.COAL));
        water.work();
        helper.assertTrue(water.getItem(0).is(RaftSurvival.FRESH_WATER.get()), "water was not purified");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void structuresAreValid(GameTestHelper helper) {
        var level = helper.getLevel();
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (String name : new String[] {"island", "platform", "wreck", "ruin"}) {
            helper.assertTrue(level.getStructureManager().get(ResourceLocation.fromNamespaceAndPath(RaftSurvival.MODID,
                    name)).isPresent(), name + " base template missing");
            var id = ResourceLocation.fromNamespaceAndPath(RaftSurvival.MODID, name);
            helper.assertTrue(registry.containsKey(id), name + " structure missing");
            var template = level.getStructureManager().get(id);
            helper.assertTrue(template.isPresent() && template.get().getSize().getX() > 0, name + " template missing");
        }
        for (String extra : new String[] {"island_big", "platform_camp", "wreck_galleon", "ruin_tower"}) {
            helper.assertTrue(level.getStructureManager().get(ResourceLocation.fromNamespaceAndPath(RaftSurvival.MODID, extra))
                    .isPresent(), extra + " template missing");
        }
        BlockPos at = helper.absolutePos(new BlockPos(2, 2, 2));
        level.getStructureManager().get(ResourceLocation.fromNamespaceAndPath(RaftSurvival.MODID, "platform"))
                .orElseThrow().placeInWorld(level, at, at, new StructurePlaceSettings(), level.random, 2);
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(at.offset(4, 1, 4));
        chest.unpackLootTable(null);
        helper.assertTrue(!chest.isEmpty(), "loot table gave nothing");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void landIsNotAShip(GameTestHelper helper) {
        helper.setBlock(WHEEL.offset(-2, -1, 0), Blocks.SAND.defaultBlockState());
        helper.setBlock(WHEEL.offset(-2, -2, 0), Blocks.STONE);
        Player player = assemble(helper);
        helper.assertTrue(!player.isPassenger(), "a ship touching land was assembled");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void netOnDeckReachesWater(GameTestHelper helper) {
        BlockPos deck = new BlockPos(4, 2, 4);
        helper.setBlock(deck.below(), Blocks.STONE);
        helper.setBlock(deck, Blocks.OAK_PLANKS);
        helper.setBlock(deck.east(), Blocks.WATER);
        helper.setBlock(deck.above(), RaftSurvival.MACHINES.get(MachineKind.FISHING_NET.ordinal()).get());
        MachineBlockEntity net = (MachineBlockEntity) helper.getBlockEntity(deck.above());
        net.work();
        helper.assertTrue(!net.isEmpty(), "net on deck caught nothing");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void netBreaksAsOne(GameTestHelper helper) {
        BlockPos nw = new BlockPos(3, 2, 3);
        var net = RaftSurvival.MACHINES.get(MachineKind.FISHING_NET.ordinal()).get();
        helper.setBlock(nw, net);
        BlockPos at = helper.absolutePos(nw);
        net.setPlacedBy(helper.getLevel(), at, helper.getBlockState(nw), null, ItemStack.EMPTY);
        helper.assertBlockPresent(net, nw.east().south());
        helper.destroyBlock(nw.east().south());
        for (BlockPos p : new BlockPos[] {nw, nw.east(), nw.south()}) helper.assertBlockPresent(Blocks.AIR, p);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void raftDriftsUnlessAnchored(GameTestHelper helper) {
        // lift the test raft to the sea's water line, whatever height the test world is at
        BlockPos base = helper.absolutePos(new BlockPos(5, 2, 5));
        BlockPos at = new BlockPos(base.getX(), Ships.WATER_LINE - 1, base.getZ());
        var level = helper.getLevel();
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-3, -1, -3), at.offset(3, 3, 3))) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Ships.FLAGS);
        }
        level.setBlockAndUpdate(at, Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(at.above(), Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity) level.getBlockEntity(at.above())).setItem(0, new ItemStack(Items.DIAMOND));
        helper.assertTrue(!Drift.shift(level, at, net.minecraft.core.Direction.EAST).isEmpty(), "raft did not move");
        helper.assertTrue(level.getBlockState(at.east()).is(Blocks.OAK_PLANKS), "plank not moved");
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(at.east().above());
        helper.assertTrue(chest != null && chest.getItem(0).is(Items.DIAMOND), "chest contents lost");
        level.setBlockAndUpdate(at.east(2), AnchorBlock.tie(RaftSurvival.ANCHOR.get().defaultBlockState(), new BlockPos(0, 0, 1)).setValue(AnchorBlock.DROPPED, true));
        helper.assertTrue(Drift.shift(level, at.east(), net.minecraft.core.Direction.EAST).isEmpty(), "anchor ignored");
        for (BlockPos p : new BlockPos[] {at.east().above(), at.east(), at.east(2)}) {
            level.removeBlockEntity(p);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Ships.FLAGS);
        }
        helper.assertTrue(!Flotsam.crateLoot(level.random).isEmpty(), "empty crate");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void deckIsSolidAndUsable(GameTestHelper helper) {
        Player player = assemble(helper);
        helper.runAfterDelay(8, () -> {
            ShipEntity ship = ship(helper);
            helper.assertTrue(!player.isPassenger(), "assembling should not seat the player");
            var pig = helper.spawn(EntityType.PIG, WHEEL.offset(-1, 1, -1));
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(pig.onGround() && pig.getY() > ship.getY() - 0.1, "pig fell through the deck: " + pig.getY());
                var chest = ship.blocks().keySet().stream().filter(p -> ship.blocks().get(p).is(Blocks.CHEST)).findFirst();
                helper.assertTrue(chest.isPresent() && ship.usable(chest.get()), "chest not usable");
                var container = new ShipContainer(ship, chest.get(), 27);
                helper.assertTrue(container.getItem(0).getCount() == 5, "chest contents not readable");
                ship.disassemble();
                assertChestKept(helper);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void thirstDrainsAndRefills(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(Thirst.get(player) == Thirst.MAX, "thirst should start full");
        Thirst.add(player, -10);
        Thirst.update(player, 1200);
        helper.assertTrue(Thirst.get(player) == 9, "thirst did not drain: " + Thirst.get(player));
        Thirst.add(player, Thirst.value(new ItemStack(RaftSurvival.FRESH_WATER.get())));
        helper.assertTrue(Thirst.get(player) == 17, "fresh water did not refill");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anchorKeyAndFuelRange(GameTestHelper helper) {
        helper.setBlock(WHEEL.offset(-1, 0, -1), AnchorBlock.tie(RaftSurvival.ANCHOR.get().defaultBlockState(), new BlockPos(0, 0, 1)));
        helper.setBlock(WHEEL.offset(-1, 0, 1), RaftSurvival.ENGINE.get());
        EngineBlockEntity engine = (EngineBlockEntity) helper.getBlockEntity(WHEEL.offset(-1, 0, 1));
        engine.setItem(0, new ItemStack(RaftSurvival.OIL.get(), 3));
        engine.setItem(1, new ItemStack(Items.COAL, 2));
        Player player = assemble(helper);
        ship(helper).drive(player);
        helper.runAfterDelay(25, () -> {
            ShipEntity ship = ship(helper);
            helper.assertTrue(ship.range() == 80, "range should be 2 loads of 40, was " + ship.range());
            AnchorPayload.handle(player);
            helper.assertTrue(ship.isAnchored(), "anchor key did nothing");
            helper.succeed();
        });
    }
}
