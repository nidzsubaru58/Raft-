package com.niz.raftsurvival;

import java.util.List;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(RaftSurvival.MODID)
public class RaftSurvival {
    public static final String MODID = "raftsurvival";
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);

    public static final DeferredBlock<SteeringWheelBlock> WHEEL = BLOCKS.register("steering_wheel",
            () -> new SteeringWheelBlock(wood().noOcclusion()));
    public static final DeferredBlock<EngineBlock> ENGINE = BLOCKS.register("engine",
            () -> new EngineBlock(engineProps(), 0, 40, 0.06F));
    public static final DeferredBlock<EngineBlock> ENGINE_MK2 = BLOCKS.register("engine_mk2",
            () -> new EngineBlock(engineProps(), 0.05, 70, 0.045F));
    public static final DeferredBlock<EngineBlock> ENGINE_MK3 = BLOCKS.register("engine_mk3",
            () -> new EngineBlock(engineProps(), 0.10, 110, 0.03F));
    public static final DeferredBlock<net.minecraft.world.level.block.Block> REINFORCED =
            BLOCKS.registerSimpleBlock("reinforced_planks", BlockBehaviour.Properties.of().strength(4.0F).sound(SoundType.WOOD));
    public static final DeferredBlock<net.minecraft.world.level.block.Block> IRON_HULL =
            BLOCKS.registerSimpleBlock("iron_hull", BlockBehaviour.Properties.of().strength(6.0F, 9.0F).sound(SoundType.METAL));
    public static final DeferredBlock<net.minecraft.world.level.block.TransparentBlock> WINDOW =
            BLOCKS.register("ship_window", () -> new net.minecraft.world.level.block.TransparentBlock(
                    BlockBehaviour.Properties.of().strength(1.0F).sound(SoundType.GLASS).noOcclusion()));
    public static final DeferredBlock<SailBlock> SAIL = BLOCKS.register("sail",
            () -> new SailBlock(BlockBehaviour.Properties.of().strength(0.8F).sound(SoundType.WOOL).noOcclusion()));
    public static final DeferredItem<Item> HAMMER =
            ITEMS.registerSimpleItem("repair_hammer", new Item.Properties().stacksTo(1));
    public static final DeferredBlock<DriveShaftBlock> PIPE = BLOCKS.register("pipe",
            () -> new DriveShaftBlock(metal()));
    public static final List<DeferredBlock<PropellerBlock>> PROPELLERS = List.of(
            propeller("small", 0.04), propeller("medium", 0.07), propeller("large", 0.10),
            propeller("huge", 0.14), propeller("huge_plus", 0.18));
    public static final DeferredBlock<net.minecraft.world.level.block.Block> FLOATER = BLOCKS.registerSimpleBlock("floater", wood());
    public static final DeferredBlock<AnchorBlock> ANCHOR = BLOCKS.register("anchor",
            () -> new AnchorBlock(BlockBehaviour.Properties.of().strength(3.0F).sound(SoundType.METAL).noOcclusion()));
    public static final DeferredBlock<WinchBlock> WINCH = BLOCKS.register("winch",
            () -> new WinchBlock(BlockBehaviour.Properties.of().strength(2.5F).sound(SoundType.WOOD).noOcclusion()));
    public static final DeferredItem<Item> CRANK = ITEMS.registerSimpleItem("crank", new Item.Properties().stacksTo(16));
    public static final DeferredItem<RopeItem> ROPE = ITEMS.register("rope", () -> new RopeItem(new Item.Properties()));
    public static final DeferredItem<Item> SCRAP = ITEMS.registerSimpleItem("scrap_metal");
    public static final DeferredItem<Item> PLASTIC = ITEMS.registerSimpleItem("plastic");
    public static final DeferredItem<Item> DRIFTWOOD = ITEMS.registerSimpleItem("driftwood");
    public static final DeferredItem<Item> FIBER = ITEMS.registerSimpleItem("plant_fiber");
    public static final DeferredItem<Item> COIL = ITEMS.registerSimpleItem("copper_coil");
    public static final DeferredItem<GrapplingHookItem> HOOK = ITEMS.register("grappling_hook",
            () -> new GrapplingHookItem(new Item.Properties().durability(64)));
    public static final List<DeferredBlock<net.minecraft.world.level.block.FenceBlock>> RAILINGS =
            java.util.stream.Stream.of("oak", "spruce", "birch", "acacia").map(wood -> BLOCKS.register(wood + "_ship_railing",
                    () -> new net.minecraft.world.level.block.FenceBlock(wood().noOcclusion()))).toList();
    public static final DeferredItem<Item> OIL = ITEMS.registerSimpleItem("oil");
    public static final DeferredBlock<RudderBlock> RUDDER = BLOCKS.register("rudder",
            () -> new RudderBlock(wood().noOcclusion()));
    public static final DeferredBlock<MastBlock> MAST = BLOCKS.register("mast",
            () -> new MastBlock(wood().noOcclusion()));
    public static final DeferredBlock<FuelTankBlock> FUEL_TANK = BLOCKS.register("fuel_tank",
            () -> new FuelTankBlock(engineProps()));
    public static final DeferredBlock<BilgePumpBlock> BILGE_PUMP = BLOCKS.register("bilge_pump",
            () -> new BilgePumpBlock(metal().noOcclusion()));
    public static final DeferredItem<SextantItem> SEXTANT = ITEMS.register("sextant",
            () -> new SextantItem(new Item.Properties().stacksTo(1)));

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    public static final DeferredHolder<EntityType<?>, EntityType<ShipEntity>> SHIP = ENTITIES.register("ship",
            () -> EntityType.Builder.<ShipEntity>of(ShipEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F).clientTrackingRange(10).updateInterval(1).build("ship"));

    public static final DeferredHolder<EntityType<?>, EntityType<Flotsam>> FLOTSAM = ENTITIES.register("flotsam",
            () -> EntityType.Builder.<Flotsam>of(Flotsam::new, MobCategory.MISC)
                    .sized(0.8F, 0.6F).clientTrackingRange(6).updateInterval(1).build("flotsam"));

    public static final DeferredHolder<EntityType<?>, EntityType<HookEntity>> HOOK_ENTITY = ENTITIES.register("hook",
            () -> EntityType.Builder.<HookEntity>of(HookEntity::new, MobCategory.MISC).noSave()
                    .sized(0.4F, 0.4F).clientTrackingRange(6).updateInterval(1).build("hook"));

    public static final DeferredHolder<EntityType<?>, EntityType<Shark>> SHARK = ENTITIES.register("shark",
            () -> EntityType.Builder.<Shark>of(Shark::new, MobCategory.MISC).noSave()
                    .sized(1.4F, 0.7F).clientTrackingRange(8).build("shark"));
    public static final DeferredItem<net.minecraft.world.item.SwordItem> SPEAR =
            spear("spear", net.minecraft.world.item.Tiers.IRON, 4);
    public static final DeferredItem<net.minecraft.world.item.SwordItem> WOODEN_SPEAR =
            spear("wooden_spear", net.minecraft.world.item.Tiers.WOOD, 3);

    private static DeferredItem<net.minecraft.world.item.SwordItem> spear(String name,
            net.minecraft.world.item.Tier tier, int damage) {
        return ITEMS.register(name, () -> new net.minecraft.world.item.SwordItem(tier, new Item.Properties().attributes(
                net.minecraft.world.item.SwordItem.createAttributes(tier, damage, -2.6F)
                        .withModifierAdded(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE,
                                new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MODID, "spear_reach"), 1.5,
                                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                                net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND))));
    }
    public static final DeferredItem<BarometerItem> BAROMETER = ITEMS.register("barometer",
            () -> new BarometerItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<GuideItem> GUIDE = ITEMS.register("raft_guide",
            () -> new GuideItem(new Item.Properties().stacksTo(1)));

    public static final DeferredRegister<com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.chunk.ChunkGenerator>>
            GENERATORS = DeferredRegister.create(Registries.CHUNK_GENERATOR, MODID);
    public static final DeferredRegister<com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.biome.BiomeSource>>
            BIOME_SOURCES = DeferredRegister.create(Registries.BIOME_SOURCE, MODID);
    static {
        GENERATORS.register("ocean", () -> RaftGenerator.CODEC);
        BIOME_SOURCES.register("ocean", () -> RaftBiomes.CODEC);
    }

    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<HelmMenu>> HELM = MENUS.register("helm",
            () -> new MenuType<>(HelmMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EngineBlockEntity>> ENGINE_ENTITY =
            BLOCK_ENTITIES.register("engine",
                    () -> BlockEntityType.Builder.of(EngineBlockEntity::new, ENGINE.get(), ENGINE_MK2.get(), ENGINE_MK3.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<EngineMenu>> ENGINE_MENU = MENUS.register("engine",
            () -> new MenuType<>(EngineMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final List<DeferredBlock<MachineBlock>> MACHINES = java.util.Arrays.stream(MachineKind.values())
            .map(kind -> BLOCKS.register(kind.id(), () -> machine(kind))).toList();
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MachineBlockEntity>> MACHINE_ENTITY =
            BLOCK_ENTITIES.register("machine", () -> BlockEntityType.Builder.of(MachineBlockEntity::new,
                    MACHINES.stream().map(DeferredBlock::get).toArray(net.minecraft.world.level.block.Block[]::new)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AnchorBlockEntity>> ANCHOR_ENTITY =
            BLOCK_ENTITIES.register("anchor",
                    () -> BlockEntityType.Builder.of(AnchorBlockEntity::new, ANCHOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FuelTankBlockEntity>> TANK_ENTITY =
            BLOCK_ENTITIES.register("fuel_tank",
                    () -> BlockEntityType.Builder.of(FuelTankBlockEntity::new, FUEL_TANK.get()).build(null));
    public static final DeferredItem<Item> FRESH_WATER = ITEMS.registerSimpleItem("fresh_water",
            new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder()
                    .nutrition(3).saturationModifier(0.4F).alwaysEdible().build()));

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MODID);
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> THIRST = ATTACHMENTS.register("thirst",
            () -> AttachmentType.builder(() -> Thirst.MAX).serialize(com.mojang.serialization.Codec.INT).build());
    public static final DeferredItem<FlaskItem> TIDE_FLASK = ITEMS.register("tide_flask",
            () -> new FlaskItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE)));

    static {
        MACHINES.forEach(m -> ITEMS.registerSimpleBlockItem(m.getId().getPath(), m));
        ITEMS.registerSimpleBlockItem("pipe", PIPE);
        ITEMS.registerSimpleBlockItem("rudder", RUDDER);
        ITEMS.registerSimpleBlockItem("mast", MAST);
        ITEMS.registerSimpleBlockItem("fuel_tank", FUEL_TANK);
        ITEMS.registerSimpleBlockItem("bilge_pump", BILGE_PUMP);
        ITEMS.registerSimpleBlockItem("anchor", ANCHOR);
        ITEMS.registerSimpleBlockItem("winch", WINCH);
        ITEMS.registerSimpleBlockItem("engine_mk2", ENGINE_MK2);
        ITEMS.registerSimpleBlockItem("engine_mk3", ENGINE_MK3);
        ITEMS.registerSimpleBlockItem("reinforced_planks", REINFORCED);
        ITEMS.registerSimpleBlockItem("iron_hull", IRON_HULL);
        ITEMS.registerSimpleBlockItem("ship_window", WINDOW);
        ITEMS.registerSimpleBlockItem("sail", SAIL);
        PROPELLERS.forEach(p -> ITEMS.registerSimpleBlockItem(p.getId().getPath(), p));
        ITEMS.registerSimpleBlockItem("steering_wheel", WHEEL);
        ITEMS.registerSimpleBlockItem("engine", ENGINE);
        ITEMS.registerSimpleBlockItem("floater", FLOATER);
        RAILINGS.forEach(r -> ITEMS.registerSimpleBlockItem(r.getId().getPath(), r));
    }

    /** A 3x4 oak deck between two spruce logs, which stick out one block behind and two in front. */
    static void buildStarterRaft(ServerLevel level, BlockPos centre) {
        var log = Blocks.SPRUCE_LOG.defaultBlockState().setValue(
                net.minecraft.world.level.block.RotatedPillarBlock.AXIS, net.minecraft.core.Direction.Axis.Z);
        for (int z = -3; z <= 3; z++) {
            level.setBlockAndUpdate(centre.offset(-2, 0, z), log);
            level.setBlockAndUpdate(centre.offset(2, 0, z), log);
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = -2; z <= 1; z++) {
                level.setBlockAndUpdate(centre.offset(x, 0, z), Blocks.OAK_PLANKS.defaultBlockState());
            }
        }
    }

    private static DeferredBlock<PropellerBlock> propeller(String size, double boost) {
        return BLOCKS.register("propeller_" + size, () -> new PropellerBlock(metal().noOcclusion(), boost));
    }

    private static MachineBlock machine(MachineKind kind) {
        var properties = BlockBehaviour.Properties.of().strength(2.0F).sound(SoundType.WOOD).noOcclusion();
        return kind == MachineKind.FISHING_NET ? new FishingNetBlock(properties) : new MachineBlock(properties, kind);
    }

    private static BlockBehaviour.Properties engineProps() {
        return BlockBehaviour.Properties.of().strength(3.5F).sound(SoundType.METAL).noOcclusion();
    }

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().strength(2.5F).sound(SoundType.COPPER);
    }

    private static BlockBehaviour.Properties wood() {
        return BlockBehaviour.Properties.of().strength(2.0F).sound(SoundType.WOOD);
    }

    public RaftSurvival(IEventBus modBus) {
        BLOCKS.register(modBus);
        GENERATORS.register(modBus);
        BIOME_SOURCES.register(modBus);
        if (System.getenv("RAFT_SMOKE") != null) NeoForge.EVENT_BUS.addListener(SmokeTest::run);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        MENUS.register(modBus);
        ATTACHMENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener(Thirst::onTick);
        NeoForge.EVENT_BUS.addListener(Drift::onTick);
        NeoForge.EVENT_BUS.addListener(Thirst::onDrink);
        NeoForge.EVENT_BUS.addListener(Nav::onSpyglass);
        modBus.addListener((RegisterPayloadHandlersEvent e) -> {
            var registrar = e.registrar("1");
            registrar.playToClient(ThirstPayload.TYPE, ThirstPayload.CODEC,
                    (payload, context) -> ThirstPayload.client = payload.value());
            registrar.playToClient(NavPayload.TYPE, NavPayload.CODEC, (payload, context) -> payload.receive());
            registrar.playToServer(AnchorPayload.TYPE, AnchorPayload.CODEC,
                    (payload, context) -> AnchorPayload.handle(context.player()));
            registrar.playToServer(ShipEditPayload.TYPE, ShipEditPayload.CODEC,
                    (payload, context) -> payload.handle(context.player()));
            registrar.playToClient(ShipBlockPayload.TYPE, ShipBlockPayload.CODEC,
                    (payload, context) -> payload.apply(context.player()));
            registrar.playToServer(ShipUsePayload.TYPE, ShipUsePayload.CODEC,
                    (payload, context) -> payload.handle(context.player()));
        });
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent e) ->
                e.put(SHARK.get(), Shark.attributes().build()));
        // let Shift + right click reach the wheel even while holding an item
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            if (e.getEntity().isShiftKeyDown() && e.getLevel().getBlockState(e.getPos()).is(WHEEL.get())
                    || e.getEntity().isShiftKeyDown() && e.getEntity().getMainHandItem().isEmpty() == false
                    && (e.getLevel().getBlockState(e.getPos()).is(ANCHOR.get())
                    || e.getLevel().getBlockState(e.getPos()).is(WINCH.get()))) {
                e.setUseBlock(TriState.TRUE);
                e.setUseItem(TriState.FALSE);
            }
        });
        modBus.addListener(RaftSurvival::creativeTab);
        NeoForge.EVENT_BUS.addListener(RaftSurvival::firstJoin);
        if (FMLEnvironment.dist == Dist.CLIENT) ClientCamera.init(modBus);
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            e.accept(WHEEL.get());
            e.accept(ENGINE.get());
            e.accept(FLOATER.get());
            e.accept(OIL.get());
            e.accept(RUDDER.get());
            e.accept(MAST.get());
            e.accept(FUEL_TANK.get());
            e.accept(BILGE_PUMP.get());
            e.accept(SEXTANT.get());
            e.accept(WOODEN_SPEAR.get());
            e.accept(SPEAR.get());
            e.accept(BAROMETER.get());
            e.accept(GUIDE.get());
            e.accept(PIPE.get());
            e.accept(ANCHOR.get());
            e.accept(ROPE.get());
            e.accept(WINCH.get());
            e.accept(CRANK.get());
            List.of(SCRAP, PLASTIC, DRIFTWOOD, FIBER, COIL, HOOK).forEach(i -> e.accept(i.get()));
            RAILINGS.forEach(r -> e.accept(r.get()));
            e.accept(ENGINE_MK2.get());
            e.accept(ENGINE_MK3.get());
            e.accept(REINFORCED.get());
            e.accept(IRON_HULL.get());
            e.accept(WINDOW.get());
            e.accept(SAIL.get());
            e.accept(HAMMER.get());
            MACHINES.forEach(m -> e.accept(m.get()));
            e.accept(FRESH_WATER.get());
            e.accept(TIDE_FLASK.get());
            PROPELLERS.forEach(p -> e.accept(p.get()));
        }
    }

    // Raft World: a small bare raft the first time a player joins, with nothing in the pockets
    private static void firstJoin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.serverLevel();
        if (level.dimension() != Level.OVERWORLD) return;
        if (!Ships.isRaftWorld(level.getChunkSource().getGenerator())) return;
        CompoundTag saved = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (saved.getBoolean("raftsurvival_started")) return;

        BlockPos c = new BlockPos(player.getBlockX(), 62, player.getBlockZ());
        if (level.getBlockState(c).is(Blocks.WATER)) {
            buildStarterRaft(level, c);
        } else if (!level.getBlockState(c).is(net.minecraft.tags.BlockTags.PLANKS)) {
            return;
        }
        player.teleportTo(c.getX() + 0.5, 63, c.getZ() + 0.5);
        saved.putBoolean("raftsurvival_started", true);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, saved);
    }
}
