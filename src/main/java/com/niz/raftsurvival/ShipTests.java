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
        helper.setBlock(WHEEL.offset(-1, 0, 0), RaftSurvival.WINCH.get().defaultBlockState().setValue(WinchBlock.CRANK, true));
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
    public static void bothCopiesOfAShipAreKept(GameTestHelper helper) {
        ShipEntity server = new ShipEntity(RaftSurvival.SHIP.get(), helper.getLevel());
        ShipEntity client = new ShipEntity(RaftSurvival.SHIP.get(), helper.getLevel());
        client.setId(server.getId());
        server.onAddedToLevel();
        client.onAddedToLevel();
        var found = ShipEntity.on(helper.getLevel());
        helper.assertTrue(found.stream().anyMatch(s -> s == client) && found.stream().anyMatch(s -> s == server),
                "one copy of the ship was lost");
        client.onRemovedFromLevel();
        helper.assertTrue(ShipEntity.on(helper.getLevel()).stream().anyMatch(s -> s == server), "wrong copy removed");
        server.onRemovedFromLevel();
        helper.assertTrue(!Flotsam.crateLoot(helper.getLevel().random).isEmpty(), "empty crate");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void deckIsSolidAndUsable(GameTestHelper helper) {
        Player player = assemble(helper);
        helper.runAfterDelay(8, () -> {
            ShipEntity ship = ship(helper);
            helper.assertTrue(!player.isPassenger(), "assembling should not seat the player");
            // without free will, or it can wander off the edge of this small deck
            var pig = helper.spawnWithNoFreeWill(EntityType.PIG, WHEEL.offset(-1, 1, -1));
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
    public static void buildAndBreakOnAssembledShip(GameTestHelper helper) {
        Player player = assemble(helper);
        helper.runAfterDelay(10, () -> {
            ShipEntity ship = ship(helper);
            BlockPos deck = ship.blocks().keySet().stream()
                    .filter(p -> ship.blocks().get(p).is(Blocks.CHEST)).findFirst().orElseThrow();
            var at = ship.toWorld(deck.getX(), deck.getY() + 3, deck.getZ());
            player.setPos(at.x, at.y, at.z);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.BARREL, 2));
            int before = ship.blocks().size();
            ship.placeBlock(player, deck, net.minecraft.core.Direction.UP);
            helper.assertTrue(ship.blocks().size() == before + 1, "block was not placed");
            helper.assertTrue(ship.blockData().containsKey(deck.above()), "barrel has no storage");
            ship.breakBlock(player, deck.above());
            helper.assertTrue(ship.blocks().size() == before, "block was not broken");
            ship.placeBlock(player, deck, net.minecraft.core.Direction.UP);
            ship.disassemble();
            boolean barrel = BlockPos.betweenClosedStream(WHEEL.offset(-5, -2, -5), WHEEL.offset(5, 4, 5))
                    .anyMatch(p -> helper.getBlockState(p).is(Blocks.BARREL));
            helper.assertTrue(barrel, "placed block was lost on disassembly");
            helper.succeed();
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
        helper.setBlock(WHEEL.offset(-1, 0, 0), RaftSurvival.WINCH.get().defaultBlockState().setValue(WinchBlock.CRANK, true));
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

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void everyRecipeLoads(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        for (String name : new String[] {"acacia_ship_railing", "anchor", "birch_ship_railing", "cargo_crate", "copper_coil", "crank", "driftwood_planks", "drying_rack", "engine", "engine_mk2", "engine_mk3", "fishing_net", "floater", "generator", "grappling_hook", "grill", "iron_hull", "oak_ship_railing", "oil", "pipe", "plant_fiber_kelp", "plant_fiber_seagrass", "propeller_huge", "propeller_huge_plus", "propeller_large", "propeller_medium", "propeller_small", "rain_collector", "reinforced_planks", "repair_hammer", "rope", "rope_fiber", "sail", "ship_window", "spruce_ship_railing", "steering_wheel", "water_purifier", "winch", "rudder", "mast", "fuel_tank", "bilge_pump", "sextant", "spear", "wooden_spear", "barometer", "raft_guide"}) {
            helper.assertTrue(recipes.byKey(ResourceLocation.fromNamespaceAndPath(RaftSurvival.MODID, name)).isPresent(),
                    "recipe did not load: " + name);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void grillMeltsScrapAndCooks(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at, RaftSurvival.MACHINES.get(MachineKind.GRILL.ordinal()).get());
        MachineBlockEntity grill = (MachineBlockEntity) helper.getBlockEntity(at);
        grill.setItem(0, new ItemStack(Items.COD));
        grill.setItem(1, new ItemStack(RaftSurvival.SCRAP.get()));
        grill.setItem(2, new ItemStack(Items.COAL));
        grill.work();
        grill.work();
        helper.assertTrue(grill.countItem(Items.COOKED_COD) == 1, "fish not cooked");
        helper.assertTrue(grill.countItem(Items.IRON_NUGGET) == 3, "scrap not melted");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void hookReelsInFlotsam(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        var from = helper.absoluteVec(new net.minecraft.world.phys.Vec3(3.5, 3, 3.5));
        player.setPos(from);
        Flotsam thing = new Flotsam(RaftSurvival.FLOTSAM.get(), helper.getLevel());
        thing.setItem(new ItemStack(RaftSurvival.PLASTIC.get()));
        thing.setPos(from.add(0, 0, 4));
        // water under it, or it counts as washed up and vanishes
        helper.setBlock(new BlockPos(3, 2, 7), Blocks.WATER);
        helper.getLevel().addFreshEntity(thing);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(RaftSurvival.HOOK.get()));
        // a gentle throw: it falls short, comes back, and must bring the plastic along
        player.setYRot(0);
        player.setXRot(0);
        HookEntity hook = new HookEntity(RaftSurvival.HOOK_ENTITY.get(), helper.getLevel());
        hook.launch(player, 0);
        hook.setPos(thing.position());
        helper.getLevel().addFreshEntity(hook);
        helper.succeedWhen(() -> helper.assertTrue(
                player.getInventory().countItem(RaftSurvival.PLASTIC.get()) == 1, "not reeled in yet"));
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void railingsJoinUp(GameTestHelper helper) {
        BlockPos a = new BlockPos(3, 2, 3), b = a.east();
        helper.setBlock(a, RaftSurvival.RAILINGS.get(0).get());
        helper.setBlock(b, RaftSurvival.RAILINGS.get(2).get());
        helper.runAfterDelay(2, () -> {
            var state = helper.getBlockState(b);
            var joined = state.updateShape(net.minecraft.core.Direction.WEST, helper.getBlockState(a),
                    helper.getLevel(), helper.absolutePos(b), helper.absolutePos(a));
            helper.assertTrue(joined.getValue(net.minecraft.world.level.block.FenceBlock.WEST), "railings do not join");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void tankFeedsEnginesThroughPipes(GameTestHelper helper) {
        BlockPos tankAt = new BlockPos(2, 2, 2), pipeAt = tankAt.east(), engineAt = pipeAt.east();
        helper.setBlock(tankAt, RaftSurvival.FUEL_TANK.get());
        helper.setBlock(pipeAt, RaftSurvival.PIPE.get());
        helper.setBlock(engineAt, RaftSurvival.ENGINE.get());
        FuelTankBlockEntity tank = (FuelTankBlockEntity) helper.getBlockEntity(tankAt);
        tank.setItem(0, new ItemStack(RaftSurvival.OIL.get(), 20));
        tank.setItem(1, new ItemStack(Items.COAL, 5));
        tank.feed();
        EngineBlockEntity engine = (EngineBlockEntity) helper.getBlockEntity(engineAt);
        helper.assertTrue(engine.getItem(0).getCount() == 8, "oil not fed: " + engine.getItem(0));
        helper.assertTrue(engine.getItem(1).getCount() == 5, "coal not fed: " + engine.getItem(1));
        helper.assertTrue(tank.getItem(0).getCount() == 12, "tank kept its oil: " + tank.getItem(0));
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void shipTankFillsEngine(GameTestHelper helper) {
        helper.setBlock(WHEEL.offset(-1, 0, 1), RaftSurvival.ENGINE.get());
        helper.setBlock(WHEEL.offset(-1, 0, 0), RaftSurvival.FUEL_TANK.get());
        FuelTankBlockEntity tank = (FuelTankBlockEntity) helper.getBlockEntity(WHEEL.offset(-1, 0, 0));
        tank.setItem(0, new ItemStack(RaftSurvival.OIL.get(), 10));
        tank.setItem(1, new ItemStack(Items.COAL, 10));
        Player player = assemble(helper);
        ship(helper).drive(player);
        helper.runAfterDelay(35, () -> {
            ShipEntity ship = ship(helper);
            helper.assertTrue(ship.oil() == 10 && ship.coal() == 10, "fuel lost: " + ship.oil() + "/" + ship.coal());
            helper.assertTrue(ship.range() == 400, "range with tank was " + ship.range());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void leakFloodsAndIsKept(GameTestHelper helper) {
        helper.setBlock(WHEEL.offset(-1, 0, 0), RaftSurvival.BILGE_PUMP.get());
        Player player = assemble(helper);
        ship(helper).leak();
        helper.runAfterDelay(20, () -> {
            ShipEntity ship = ship(helper);
            float water = ship.water();
            helper.assertTrue(water > 0, "leak let no water in");
            ship.pumpByHand(player);
            helper.assertTrue(ship.water() < water, "pump did nothing");
            ship.setWater(100);
            helper.assertTrue(ship.sinking(), "full ship did not sink");
            ship.setWater(40);
            helper.assertTrue(!ship.sinking(), "pumped ship stayed sunk");
            ship.disassemble();
            for (BlockPos p : BlockPos.betweenClosed(WHEEL.offset(-4, -2, -4), WHEEL.offset(4, 3, 4))) {
                var state = helper.getBlockState(p);
                if (!state.is(RaftSurvival.WHEEL.get())) continue;
                helper.assertTrue(state.getValue(SteeringWheelBlock.LEAKS) == 1, "leak not saved");
                helper.assertTrue(state.getValue(SteeringWheelBlock.WATER) == 2, "water not saved");
                player.getInventory().add(new ItemStack(Items.OAK_PLANKS, 4));
                SteeringWheelBlock.repair(helper.getLevel(), helper.absolutePos(p), state, player);
                helper.assertTrue(helper.getBlockState(p).getValue(SteeringWheelBlock.LEAKS) == 0, "leak not patched");
                helper.succeed();
                return;
            }
            helper.fail("wheel not found");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void rudderAndMastHelp(GameTestHelper helper) {
        helper.setBlock(WHEEL.offset(-1, 0, 0), RaftSurvival.RUDDER.get());
        helper.setBlock(WHEEL.offset(0, 0, -1), RaftSurvival.MAST.get());
        helper.setBlock(WHEEL.offset(1, 0, -1), RaftSurvival.SAIL.get());
        assemble(helper);
        ShipEntity ship = ship(helper);
        helper.assertTrue(ship.turnRate() == 2.0F, "rudder did nothing: " + ship.turnRate());
        helper.assertTrue(ship.mastSails() == 1, "sail on mast not counted");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void navigationTagsExist(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (var tag : java.util.List.of(Nav.ISLANDS, Nav.WRECKS)) {
            helper.assertTrue(registry.getTag(tag).map(set -> set.size() > 0).orElse(false), "empty tag " + tag.location());
        }
        helper.assertTrue(Nav.point(Nav.bearing(1, 0)).equals("Timur"), "east is wrong");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void sharkRamsAndStrikeHurts(GameTestHelper helper) {
        helper.setBlock(WHEEL.offset(-1, 0, 0), RaftSurvival.MAST.get());
        assemble(helper);
        ShipEntity ship = ship(helper);
        Shark shark = RaftSurvival.SHARK.get().create(helper.getLevel());
        helper.assertTrue(shark != null && shark.getMaxHealth() == 30, "shark has no attributes");
        shark.ram(ship);
        float rammed = ship.damage();
        helper.assertTrue(rammed >= 4, "ramming did nothing");
        ship.strike();
        helper.assertTrue(ship.damage() > rammed, "lightning did nothing");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void barometerAndGuide(GameTestHelper helper) {
        helper.assertTrue(BarometerItem.forecast(true, true, 0, 10, 10).contains("sekarang"), "storm not reported");
        helper.assertTrue(BarometerItem.forecast(true, false, 0, 100, 2400).contains("2 minit"), "wrong forecast");
        helper.assertTrue(Guide.PAGES.size() > 5, "guide is empty");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void oceanPlanIsSound(GameTestHelper helper) {
        long seed = 1234;
        helper.assertTrue(Math.abs(WorldPlan.depth(seed, 0, 0) - 50) <= 7, "spawn depth " + WorldPlan.depth(seed, 0, 0));
        helper.assertTrue(WorldPlan.depth(seed, 3000, 0) > 95, "far sea is not deep");
        var kinds = new java.util.HashSet<Integer>();
        var sound = new java.util.HashSet<Integer>();
        var sunk = new java.util.HashSet<Integer>();
        for (int x = -15; x < 15; x++) {
            for (int z = -15; z < 15; z++) {
                var island = WorldPlan.island(seed, x, z);
                if (island != null) {
                    kinds.add(island.variant());
                    helper.assertTrue(island.radius() * 2 >= 100 && island.radius() * 2.3 <= 300, "bad size " + island.radius());
                }
                var ship = WorldPlan.ship(seed, x, z, false);
                if (ship != null) sound.add(ship.variant());
                var wreck = WorldPlan.ship(seed, x, z, true);
                if (wreck != null) sunk.add(wreck.variant());
            }
        }
        helper.assertTrue(kinds.size() >= 50, "island kinds: " + kinds.size());
        helper.assertTrue(sound.size() == 25 && sunk.size() == 25, "ship kinds: " + sound.size() + "/" + sunk.size());
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void sharkSwimsWithNobodyToHunt(GameTestHelper helper) {
        for (int x = 0; x <= 10; x++) {
            for (int z = 0; z <= 10; z++) {
                boolean wall = x == 0 || z == 0 || x == 10 || z == 10;
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 2, z), wall ? Blocks.STONE : Blocks.WATER);
                helper.setBlock(new BlockPos(x, 3, z), wall ? Blocks.STONE : Blocks.WATER);
            }
        }
        var shark = helper.spawn(RaftSurvival.SHARK.get(), new BlockPos(5, 2, 5));
        var start = shark.position();
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(shark.position().distanceTo(start) > 0.5, "shark did not move");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 150)
    public static void pumpRunsWithoutADriver(GameTestHelper helper) {
        helper.setBlock(WHEEL.offset(-1, 0, 0), RaftSurvival.ENGINE.get());
        helper.setBlock(WHEEL.offset(-1, 0, -1), RaftSurvival.PIPE.get());
        helper.setBlock(WHEEL.offset(0, 0, -1), RaftSurvival.BILGE_PUMP.get());
        EngineBlockEntity engine = (EngineBlockEntity) helper.getBlockEntity(WHEEL.offset(-1, 0, 0));
        engine.setItem(0, new ItemStack(RaftSurvival.OIL.get(), 3));
        engine.setItem(1, new ItemStack(Items.COAL, 3));
        assemble(helper);
        helper.runAfterDelay(10, () -> ship(helper).setWater(40));
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(ship(helper).water() < 39, "pump idle: " + ship(helper).water());
            helper.succeed();
        });
    }
}
