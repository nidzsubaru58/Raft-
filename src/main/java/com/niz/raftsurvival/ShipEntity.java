package com.niz.raftsurvival;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.HasCustomInventoryScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;

/** The raft while sailing. Moves like a boat: the driver's client steers it. */
public class ShipEntity extends Entity implements IEntityWithComplexSpawn, HasCustomInventoryScreen {
    private static final EntityDataAccessor<Boolean> FUELED =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.BOOLEAN);

    private final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
    private final Map<BlockPos, CompoundTag> blockData = new HashMap<>();
    private float baseYaw;
    private double speed;
    private double travelled;
    private Vec3 lastPos;
    private Entity lastRider;
    private int lerpSteps;
    private double lerpX, lerpY, lerpZ, lerpYaw;

    public ShipEntity(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
    }

    public void load(Map<BlockPos, BlockState> states, Map<BlockPos, CompoundTag> data, float yaw) {
        blocks.putAll(states);
        blockData.putAll(data);
        baseYaw = yaw;
    }

    public Map<BlockPos, BlockState> blocks() { return blocks; }
    public float baseYaw() { return baseYaw; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(FUELED, false);
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player player ? player : null;
    }

    @Override
    public boolean shouldRiderSit() { return false; }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        return Vec3.directionFromRotation(0, getYRot()).scale(-0.9);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpYaw = yRot;
        lerpSteps = 5;
    }

    @Override
    public void openCustomInventoryScreen(Player player) {
        HelmMenu.open(player, null, this);
    }

    /** Snap heading and position to the block grid. Runs on the driver's client. */
    public void align() {
        speed = 0;
        setYRot(Math.round(getYRot() / 90.0F) * 90.0F);
        setPos(Math.floor(getX()) + 0.5, getY(), Math.floor(getZ()) + 0.5);
    }

    @Override
    public void tick() {
        super.tick();
        if (isControlledByLocalInstance()) {
            lerpSteps = 0;
            syncPacketPositionCodec(getX(), getY(), getZ());
        } else if (lerpSteps > 0) {
            lerpPositionAndRotationStep(lerpSteps--, lerpX, lerpY, lerpZ, lerpYaw, 0);
        }

        if (level().isClientSide && position().distanceToSqr(xo, yo, zo) > 0.001) wake();

        LivingEntity driver = getControllingPassenger();
        if (driver != null && isControlledByLocalInstance()) steer(driver);

        if (!level().isClientSide) {
            if (driver != null) {
                lastRider = driver;
                useFuel();
            } else if (tickCount > 5) {
                disassemble();
            }
        }
    }

    private void wake() {
        double rad = Math.toRadians(getYRot() - baseYaw);
        double cos = Math.cos(rad), sin = Math.sin(rad);
        for (BlockPos rel : blocks.keySet()) {
            if (rel.getY() > -1 || random.nextInt(12) != 0) continue;
            double x = getX() + rel.getX() * cos - rel.getZ() * sin + random.nextDouble() - 0.5;
            double z = getZ() + rel.getX() * sin + rel.getZ() * cos + random.nextDouble() - 0.5;
            level().addParticle(ParticleTypes.SPLASH, x, getY(), z, 0, 0.05, 0);
        }
    }

    private void steer(LivingEntity driver) {
        double max = entityData.get(FUELED) ? 0.25 : 0.1;
        double target = Mth.clamp(driver.zza, -0.4F, 1.0F) * max;
        speed += Mth.clamp(target - speed, -0.008, 0.008);
        float yaw = getYRot() - Math.signum(driver.xxa) * 1.5F;
        Vec3 next = position().add(Vec3.directionFromRotation(0, yaw).scale(speed));
        if (yaw == getYRot() && speed == 0) return;
        if (!fits(next, yaw)) {
            speed = 0;
            return;
        }
        setYRot(yaw);
        setPos(next.x, next.y, next.z);
    }

    private boolean fits(Vec3 origin, float yaw) {
        double rad = Math.toRadians(yaw - baseYaw);
        double cos = Math.cos(rad), sin = Math.sin(rad);
        for (BlockPos rel : blocks.keySet()) {
            double x = origin.x + rel.getX() * cos - rel.getZ() * sin;
            double z = origin.z + rel.getX() * sin + rel.getZ() * cos;
            BlockPos at = BlockPos.containing(x, origin.y + rel.getY() + 0.5, z);
            if (!level().isLoaded(at) || !Ships.isOpen(level().getBlockState(at))) return false;
        }
        return true;
    }

    // one oil unit lasts 40 blocks
    private void useFuel() {
        BlockPos engine = null;
        for (Map.Entry<BlockPos, BlockState> e : blocks.entrySet()) {
            if (e.getValue().is(RaftSurvival.ENGINE.get()) && e.getValue().getValue(EngineBlock.FUEL) > 0) {
                engine = e.getKey();
                break;
            }
        }
        entityData.set(FUELED, engine != null);
        if (lastPos != null && engine != null) travelled += position().distanceTo(lastPos);
        lastPos = position();
        if (engine != null && travelled >= 40) {
            travelled = 0;
            BlockState s = blocks.get(engine);
            blocks.put(engine, s.setValue(EngineBlock.FUEL, s.getValue(EngineBlock.FUEL) - 1));
        }
    }

    /** Snap to the grid and the nearest quarter turn, then put the blocks back. */
    void disassemble() {
        if (isRemoved()) return;
        if (lastRider != null) lastRider.stopRiding();
        int turns = Math.floorMod(Math.round((getYRot() - baseYaw) / 90.0F), 4);
        Rotation rotation = Rotation.values()[turns];
        BlockPos origin = BlockPos.containing(getX(), getY() + 0.5, getZ());
        origin = findSpace(origin, rotation);

        List<BlockPos> order = new ArrayList<>(blocks.keySet());
        order.sort(Comparator.comparingInt((BlockPos p) -> p.getY()));
        for (BlockPos rel : order) {
            BlockPos to = origin.offset(rel.rotate(rotation));
            BlockState state = blocks.get(rel).rotate(level(), to, rotation);
            if (!Ships.isOpen(level().getBlockState(to))) {
                Block.dropResources(state, level(), to);
                continue;
            }
            level().setBlock(to, state, Ships.FLAGS);
            CompoundTag tag = blockData.get(rel);
            BlockEntity be = level().getBlockEntity(to);
            if (tag != null && be != null) {
                be.loadWithComponents(tag, level().registryAccess());
                be.setChanged();
                level().sendBlockUpdated(to, state, state, Block.UPDATE_CLIENTS);
            }
        }
        if (lastRider != null && lastRider.isAlive()) {
            Vec3 back = Vec3.directionFromRotation(0, Math.round(getYRot() / 90.0F) * 90.0F).scale(-1);
            lastRider.teleportTo(origin.getX() + 0.5 + back.x, origin.getY(), origin.getZ() + 0.5 + back.z);
        }
        discard();
    }

    private BlockPos findSpace(BlockPos start, Rotation rotation) {
        for (int up = 0; up <= 1; up++) {
            for (int r = 0; r <= 2; r++) {
                for (int x = -r; x <= r; x++) {
                    for (int z = -r; z <= r; z++) {
                        BlockPos origin = start.offset(x, up, z);
                        if (blocks.keySet().stream().allMatch(rel ->
                                Ships.isOpen(level().getBlockState(origin.offset(rel.rotate(rotation)))))) {
                            return origin;
                        }
                    }
                }
            }
        }
        return start;
    }

    private CompoundTag writeShip(boolean withData) {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        blocks.forEach((rel, state) -> {
            CompoundTag entry = new CompoundTag();
            entry.putLong("pos", rel.asLong());
            entry.put("state", NbtUtils.writeBlockState(state));
            if (withData && blockData.containsKey(rel)) entry.put("data", blockData.get(rel));
            list.add(entry);
        });
        tag.put("blocks", list);
        tag.putFloat("baseYaw", baseYaw);
        return tag;
    }

    private void readShip(CompoundTag tag) {
        blocks.clear();
        blockData.clear();
        for (Tag t : tag.getList("blocks", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) t;
            BlockPos rel = BlockPos.of(entry.getLong("pos"));
            blocks.put(rel, NbtUtils.readBlockState(level().holderLookup(Registries.BLOCK), entry.getCompound("state")));
            if (entry.contains("data")) blockData.put(rel, entry.getCompound("data"));
        }
        baseYaw = tag.getFloat("baseYaw");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("ship", writeShip(true));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        readShip(tag.getCompound("ship"));
    }

    @Override
    public void writeSpawnData(RegistryFriendlyByteBuf buffer) {
        buffer.writeNbt(writeShip(false));
    }

    @Override
    public void readSpawnData(RegistryFriendlyByteBuf buffer) {
        CompoundTag tag = buffer.readNbt();
        if (tag != null) readShip(tag);
    }
}
