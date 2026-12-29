package com.niz.raftsurvival;

import java.util.List;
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
            () -> new EngineBlock(BlockBehaviour.Properties.of().strength(3.5F).sound(SoundType.METAL)));
    public static final DeferredBlock<DriveShaftBlock> PIPE = BLOCKS.register("pipe",
            () -> new DriveShaftBlock(metal()));
    public static final List<DeferredBlock<PropellerBlock>> PROPELLERS = List.of(
            propeller("small", 0.04), propeller("medium", 0.07), propeller("large", 0.10),
            propeller("huge", 0.14), propeller("huge_plus", 0.18));
    public static final DeferredBlock<net.minecraft.world.level.block.Block> FLOATER = BLOCKS.registerSimpleBlock("floater", wood());
    public static final DeferredBlock<net.minecraft.world.level.block.Block> ANCHOR =
            BLOCKS.registerSimpleBlock("anchor", BlockBehaviour.Properties.of().strength(3.0F).sound(SoundType.METAL));
    public static final DeferredItem<Item> OIL = ITEMS.registerSimpleItem("oil");

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    public static final DeferredHolder<EntityType<?>, EntityType<ShipEntity>> SHIP = ENTITIES.register("ship",
            () -> EntityType.Builder.<ShipEntity>of(ShipEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F).clientTrackingRange(10).updateInterval(1).build("ship"));

    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<HelmMenu>> HELM = MENUS.register("helm",
            () -> new MenuType<>(HelmMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EngineBlockEntity>> ENGINE_ENTITY =
            BLOCK_ENTITIES.register("engine",
                    () -> BlockEntityType.Builder.of(EngineBlockEntity::new, ENGINE.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<EngineMenu>> ENGINE_MENU = MENUS.register("engine",
            () -> new MenuType<>(EngineMenu::new, FeatureFlags.DEFAULT_FLAGS));

    static {
        ITEMS.registerSimpleBlockItem("pipe", PIPE);
        ITEMS.registerSimpleBlockItem("anchor", ANCHOR);
        PROPELLERS.forEach(p -> ITEMS.registerSimpleBlockItem(p.getId().getPath(), p));
        ITEMS.registerSimpleBlockItem("steering_wheel", WHEEL);
        ITEMS.registerSimpleBlockItem("engine", ENGINE);
        ITEMS.registerSimpleBlockItem("floater", FLOATER);
    }

    private static DeferredBlock<PropellerBlock> propeller(String size, double boost) {
        return BLOCKS.register("propeller_" + size, () -> new PropellerBlock(metal().noOcclusion(), boost));
    }

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().strength(2.5F).sound(SoundType.COPPER);
    }

    private static BlockBehaviour.Properties wood() {
        return BlockBehaviour.Properties.of().strength(2.0F).sound(SoundType.WOOD);
    }

    public RaftSurvival(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        MENUS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        // let Shift + right click reach the wheel even while holding an item
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            if (e.getEntity().isShiftKeyDown() && e.getLevel().getBlockState(e.getPos()).is(WHEEL.get())) {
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
            e.accept(PIPE.get());
            e.accept(ANCHOR.get());
            PROPELLERS.forEach(p -> e.accept(p.get()));
        }
    }

    // Raft World: build a 5x5 starter raft the first time a player joins
    private static void firstJoin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.serverLevel();
        if (level.dimension() != Level.OVERWORLD) return;
        if (!(level.getChunkSource().getGenerator() instanceof FlatLevelSource)) return;
        CompoundTag saved = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (saved.getBoolean("raftsurvival_started")) return;

        BlockPos c = new BlockPos(player.getBlockX(), 62, player.getBlockZ());
        boolean hasRaft = level.getBlockState(c).is(Blocks.OAK_PLANKS);
        if (!hasRaft) {
            if (!level.getBlockState(c).is(Blocks.WATER)) return;
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    boolean corner = Math.abs(x) == 2 && Math.abs(z) == 2;
                    level.setBlockAndUpdate(c.offset(x, 0, z),
                            corner ? FLOATER.get().defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState());
                }
            }
            level.setBlockAndUpdate(c.offset(0, 1, -2), WHEEL.get().defaultBlockState());
        }
        player.teleportTo(c.getX() + 0.5, 63, c.getZ() + 0.5);
        saved.putBoolean("raftsurvival_started", true);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, saved);
    }
}
