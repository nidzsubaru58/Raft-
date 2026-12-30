package com.niz.raftsurvival;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.HasCustomInventoryScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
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

    // where everyone stands on deck, plus who is at the wheel
    private static final EntityDataAccessor<CompoundTag> CREW =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.COMPOUND_TAG);

    private static final EntityDataAccessor<Float> BOOST =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TARGET_Y =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> SINKING =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<Float> HEADING =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.FLOAT);
    // set when there was no room to disassemble: the ship waits instead of dropping blocks
    private boolean parked;

    private static final EntityDataAccessor<Boolean> ANCHORED =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> OIL =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COAL =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
    private float radius;
    private static final EntityDataAccessor<Integer> RANGE =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
    public float hudSpeed;   // client only, blocks per second
    private static final EntityDataAccessor<Float> DAMAGE =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEAT =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> OVERHEATED =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.BOOLEAN);
    private float heatRate;
    private float toughness;

    // outer blocks only: the ones that can hit something or be seen
    private List<BlockPos> hull;
    private Set<BlockPos> powered;
    private float floatY;
    public float blades, bladesO;
    public float anchorDrop = -1, anchorDropO;   // client only

    // client-only animation state
    public float wheel, wheelO, roll, rollO, pitch, pitchO;
    private double lastSpeed;

    private final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
    private final Map<BlockPos, CompoundTag> blockData = new HashMap<>();
    private float baseYaw;
    private double speed;
    private double travelled;
    private Vec3 lastPos;
    private int lerpSteps;
    private double lerpX, lerpY, lerpZ;

    // a list, not a set: the client and server copy of a ship share an id and would count as one
    private static final List<ShipEntity> LOADED = new java.util.concurrent.CopyOnWriteArrayList<>();
    private final Map<BlockPos, ShipContainer> containers = new HashMap<>();

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        LOADED.add(this);
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        LOADED.removeIf(s -> s == this);
    }

    static List<ShipEntity> on(Level level) {
        return LOADED.stream().filter(s -> s.level() == level && !s.isRemoved()).toList();
    }

    private double angle(float yaw) { return Math.toRadians(yaw - baseYaw); }

    /** From ship coordinates (block centres are whole numbers in x and z) to the world. */
    private Vec3 toWorld(Vec3 origin, float yaw, double x, double y, double z) {
        double cos = Math.cos(angle(yaw)), sin = Math.sin(angle(yaw));
        return new Vec3(origin.x + x * cos - z * sin, origin.y + y, origin.z + x * sin + z * cos);
    }

    Vec3 toWorld(double x, double y, double z) { return toWorld(position(), getYRot(), x, y, z); }

    private Vec3 toShip(Vec3 origin, float yaw, Vec3 world) {
        double cos = Math.cos(angle(yaw)), sin = Math.sin(angle(yaw));
        Vec3 d = world.subtract(origin);
        return new Vec3(d.x * cos + d.z * sin, d.y, -d.x * sin + d.z * cos);
    }

    /** Collision boxes of the ship's blocks that touch the query, as if the ship were at origin. */
    private void boxes(Vec3 origin, float yaw, net.minecraft.world.phys.AABB query, List<net.minecraft.world.phys.shapes.VoxelShape> out) {
        Vec3 mid = toShip(origin, yaw, query.getCenter());
        double half = Math.max(query.getXsize(), query.getZsize()) * 0.71 + 1;
        boolean sideways = Math.abs(Math.sin(angle(yaw))) > 0.71;
        for (int x = Mth.floor(mid.x - half); x <= Mth.ceil(mid.x + half); x++) {
            for (int y = Mth.floor(query.minY - origin.y) - 1; y <= Mth.floor(query.maxY - origin.y); y++) {
                for (int z = Mth.floor(mid.z - half); z <= Mth.ceil(mid.z + half); z++) {
                    BlockState state = blocks.get(new BlockPos(x, y, z));
                    if (state == null) continue;
                    var shape = state.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
                    for (var part : shape.toAabbs()) {
                        Vec3 c = toWorld(origin, yaw, x + part.getCenter().x - 0.5, y, z + part.getCenter().z - 0.5);
                        double hx = (sideways ? part.getZsize() : part.getXsize()) / 2;
                        double hz = (sideways ? part.getXsize() : part.getZsize()) / 2;
                        var box = new net.minecraft.world.phys.AABB(c.x - hx, c.y + part.minY, c.z - hz,
                                c.x + hx, c.y + part.maxY, c.z + hz);
                        if (box.intersects(query)) out.add(net.minecraft.world.phys.shapes.Shapes.create(box));
                    }
                }
            }
        }
    }

    /** Stops a movement at the decks of nearby ships, stepping up low edges like normal ground. */
    public static Vec3 collideDecks(Entity self, Vec3 move) {
        if (LOADED.isEmpty() || self instanceof ShipEntity || self.isPassenger() || self.noPhysics) return move;
        var box = self.getBoundingBox();
        float step = self.maxUpStep();
        var area = box.expandTowards(move).expandTowards(0, step, 0).expandTowards(0, -step, 0).inflate(1.0E-7);
        List<net.minecraft.world.phys.shapes.VoxelShape> decks = new ArrayList<>();
        for (ShipEntity ship : LOADED) {
            if (ship.level() != self.level() || ship.isRemoved() || !ship.reach().intersects(area)) continue;
            ship.boxes(ship.position(), ship.getYRot(), area, decks);
        }
        if (decks.isEmpty()) return move;
        Vec3 done = Entity.collideBoundingBox(self, move, box, self.level(), decks);
        boolean blocked = done.x != move.x || done.z != move.z;
        boolean grounded = self.onGround() || move.y < 0 && done.y != move.y;
        if (!blocked || !grounded || step <= 0) return done;
        Vec3 up = Entity.collideBoundingBox(self, new Vec3(move.x, step, move.z), box, self.level(), decks);
        Vec3 down = Entity.collideBoundingBox(self, new Vec3(0, -up.y, 0), box.move(up), self.level(), decks);
        Vec3 stepped = up.add(down);
        return stepped.horizontalDistanceSqr() > done.horizontalDistanceSqr() ? stepped : done;
    }

    /** The assembled ship whose blocks overlap this box, or null. */
    static ShipEntity touching(Level level, net.minecraft.world.phys.AABB area) {
        List<net.minecraft.world.phys.shapes.VoxelShape> found = new ArrayList<>();
        for (ShipEntity ship : on(level)) {
            if (!ship.reach().intersects(area)) continue;
            ship.boxes(ship.position(), ship.getYRot(), area, found);
            if (!found.isEmpty()) return ship;
        }
        return null;
    }

    private net.minecraft.world.phys.AABB reach() {
        double r = radius() * 1.42 + 2;
        int low = 0, high = 0;
        if (height == null) {
            for (BlockPos p : blocks.keySet()) {
                low = Math.min(low, p.getY());
                high = Math.max(high, p.getY());
            }
            height = new int[] {low, high};
        }
        return new net.minecraft.world.phys.AABB(getX() - r, getY() + height[0] - 1, getZ() - r,
                getX() + r, getY() + height[1] + 3, getZ() + r);
    }

    private int[] height;

    private boolean stands(Entity e, Vec3 origin, float yaw) {
        List<net.minecraft.world.phys.shapes.VoxelShape> under = new ArrayList<>();
        var box = e.getBoundingBox();
        boxes(origin, yaw, new net.minecraft.world.phys.AABB(box.minX, box.minY - 0.3, box.minZ, box.maxX, box.minY + 0.05, box.maxZ), under);
        return !under.isEmpty();
    }

    /** Takes whoever stands on deck along. Players move themselves, on their own client. */
    private void carry(Vec3 from, float fromYaw) {
        if (from.distanceToSqr(position()) < 1.0E-8 && fromYaw == getYRot()) return;
        for (Entity e : level().getEntities(this, reach().inflate(1))) {
            boolean mine = level().isClientSide ? e instanceof Player p && p.isLocalPlayer() : !(e instanceof Player);
            if (!mine || e.isPassenger() || e instanceof ShipEntity || !stands(e, from, fromYaw)) continue;
            Vec3 local = toShip(from, fromYaw, e.position());
            e.setPos(toWorld(local.x, local.y, local.z));
            e.setYRot(e.getYRot() + getYRot() - fromYaw);
        }
    }

    /** The first block a look ray meets, or null. */
    BlockPos pick(Vec3 eye, Vec3 look, double limit) {
        for (double d = 0; d <= limit; d += 0.05) {
            Vec3 at = toShip(position(), getYRot(), eye.add(look.scale(d)));
            BlockPos cell = BlockPos.containing(at.x + 0.5, at.y, at.z + 0.5);
            BlockState state = blocks.get(cell);
            if (state == null) continue;
            var shape = state.getShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            Vec3 in = new Vec3(at.x + 0.5 - cell.getX(), at.y - cell.getY(), at.z + 0.5 - cell.getZ());
            if (shape.toAabbs().stream().anyMatch(b -> b.contains(in))) return cell;
        }
        return null;
    }

    boolean usable(BlockPos rel) {
        BlockState state = blocks.get(rel);
        return state != null && (state.is(RaftSurvival.WHEEL.get()) || state.getBlock() instanceof AnchorBlock || state.getBlock() instanceof WinchBlock
                || slots(state) > 0);
    }

    private static int slots(BlockState state) {
        if (state.getBlock() instanceof EngineBlock) return 2;
        return state.getBlock() instanceof MachineBlock || state.getBlock() instanceof net.minecraft.world.level.block.ChestBlock
                || state.is(net.minecraft.world.level.block.Blocks.BARREL) ? 27 : 0;
    }

    /** A right click on one of the ship's blocks (server side). */
    void use(Player player, BlockPos rel, boolean sneak) {
        if (!usable(rel) || player.isSpectator()
                || player.distanceToSqr(toWorld(rel.getX(), rel.getY() + 0.5, rel.getZ())) > 64) return;
        BlockState state = blocks.get(rel);
        if (state.is(RaftSurvival.WHEEL.get())) {
            if (sneak) HelmMenu.open(player, null, this);
            else drive(player);
        } else if (state.getBlock() instanceof AnchorBlock || state.getBlock() instanceof WinchBlock) {
            if (!hasAnchor()) {
                AnchorBlock.say(player, "Perlu anchor bertali pada Win Tali yang ada Engkol");
                return;
            }
            entityData.set(ANCHORED, !sneak);
            WinchBlock.sound(level(), blockPosition());
            AnchorBlock.say(player, sneak ? "Anchor dinaikkan" : "Anchor diturunkan");
        } else {
            openContainer(player, rel, slots(state));
        }
    }

    private void openContainer(Player player, BlockPos rel, int size) {
        CompoundTag tag = blockData.get(rel);
        if (tag == null || tag.contains("LootTable")) return;
        ShipContainer container = containers.computeIfAbsent(rel, p -> new ShipContainer(this, p, size));
        var title = blocks.get(rel).getBlock().getName();
        player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inventory, p) -> size == 2
                ? new EngineMenu(id, inventory, container)
                : net.minecraft.world.inventory.ChestMenu.threeRows(id, inventory, container), title));
    }

    private void refresh(BlockPos rel) {
        ShipContainer container = containers.get(rel);
        if (container != null) container.reload();
    }

    private Vec3 helmSpot() {
        return Vec3.directionFromRotation(0, baseYaw).scale(-0.9);
    }

    void drive(Player player) {
        if (player.isPassenger() || driver() != null) return;
        parked = false;
        setDriver(player, helmSpot());
        player.startRiding(this, true);
        player.displayClientMessage(Component.literal("WASD untuk jalan, Shift untuk lepas stereng"), true);
    }

    void setAnchored(boolean down) { entityData.set(ANCHORED, down); }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 spot = helmSpot();
        return toWorld(spot.x, 0.05, spot.z);
    }

    /** Without anyone at the wheel the ship stays assembled and rides the current. */
    private void idle() {
        if (!entityData.get(SINKING) && airborne() && fits(position().add(0, -0.1, 0), getYRot())) {
            floatY = (float) getY() - 0.1F;
            entityData.set(TARGET_Y, floatY);
            setPos(getX(), floatY, getZ());
            return;
        }
        double dy = Mth.clamp(entityData.get(TARGET_Y) - getY(), -0.02, 0.02);
        if (Math.abs(dy) > 0.001 && fits(position().add(0, dy, 0), getYRot())) setPos(getX(), getY() + dy, getZ());
        speed = 0;
        if (isAnchored() || entityData.get(SINKING)) return;
        drift();
        if (!level().getBiome(blockPosition()).is(net.minecraft.tags.BiomeTags.IS_OCEAN)) return;
        var way = Drift.current(level().getGameTime());
        Vec3 next = position().add(way.getStepX() * 0.01, 0, way.getStepZ() * 0.01);
        if (fits(next, getYRot())) setPos(next.x, next.y, next.z);
    }

    public ShipEntity(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
    }

    public void load(Map<BlockPos, BlockState> states, Map<BlockPos, CompoundTag> data, float yaw) {
        blocks.putAll(states);
        blockData.putAll(data);
        baseYaw = yaw;
        entityData.set(HEADING, yaw);
    }

    public Map<BlockPos, BlockState> blocks() { return blocks; }
    public float baseYaw() { return baseYaw; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(FUELED, false);
        builder.define(CREW, new CompoundTag());
        builder.define(BOOST, 0F);
        builder.define(TARGET_Y, 0F);
        builder.define(SINKING, false);
        builder.define(HEADING, 0F);
        builder.define(ANCHORED, false);
        builder.define(OIL, 0);
        builder.define(COAL, 0);
        builder.define(RANGE, 0);
        builder.define(DAMAGE, 0F);
        builder.define(HEAT, 0F);
        builder.define(OVERHEATED, false);
    }

    public void setFloating(float surfaceY, boolean sinking) {
        floatY = surfaceY;
        entityData.set(SINKING, sinking);
        entityData.set(TARGET_Y, sinking ? surfaceY - 3 : surfaceY);
    }

    public List<BlockPos> hull() {
        if (hull == null) {
            hull = new ArrayList<>();
            for (BlockPos p : blocks.keySet()) {
                for (Direction d : Direction.values()) {
                    BlockState next = blocks.get(p.relative(d));
                    if (next == null || !next.canOcclude()) {
                        hull.add(p);
                        break;
                    }
                }
            }
        }
        return hull;
    }

    /** Propellers joined to one of the engines, directly by drive pipes. */
    private static Set<BlockPos> connected(Map<BlockPos, BlockState> blocks, Collection<BlockPos> engines) {
        Set<BlockPos> seen = new HashSet<>(engines);
        Set<BlockPos> propellers = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>(engines);
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                BlockState state = blocks.get(n);
                if (state == null || !DriveShaftBlock.connects(state, d) || !seen.add(n)) continue;
                if (state.getBlock() instanceof DriveShaftBlock) queue.add(n);
                else if (state.getBlock() instanceof PropellerBlock) propellers.add(n);
            }
        }
        return propellers;
    }

    /** Which propellers should spin (client side). */
    public boolean spins(BlockPos rel) {
        if (entityData.get(BOOST) <= 0) return false;
        if (powered == null) {
            powered = connected(blocks, blocks.keySet().stream()
                    .filter(p -> blocks.get(p).getBlock() instanceof EngineBlock).toList());
        }
        return powered.contains(rel);
    }

    public void setOffset(Entity e, Vec3 offset) {
        CompoundTag crew = entityData.get(CREW).copy();
        CompoundTag at = new CompoundTag();
        at.putDouble("x", offset.x);
        at.putDouble("y", offset.y);
        at.putDouble("z", offset.z);
        crew.put(e.getStringUUID(), at);
        entityData.set(CREW, crew);
    }

    public void setDriver(Entity e, Vec3 offset) {
        setOffset(e, offset);
        CompoundTag crew = entityData.get(CREW).copy();
        String previous = crew.getString("driver");
        if (!previous.equals(e.getStringUUID())) crew.remove(previous);
        crew.putString("driver", e.getStringUUID());
        entityData.set(CREW, crew);
    }

    boolean isDriver(Entity e) {
        return e.getStringUUID().equals(entityData.get(CREW).getString("driver"));
    }

    private static Vec3 offset(CompoundTag at) {
        return new Vec3(at.getDouble("x"), at.getDouble("y"), at.getDouble("z"));
    }

    private Player driver() {
        for (Entity e : getPassengers()) {
            if (e instanceof Player player && isDriver(player)) return player;
        }
        return null;
    }

    public boolean isParked() { return parked; }
    public boolean isAnchored() { return entityData.get(ANCHORED); }
    public int oil() { return entityData.get(OIL); }
    public int coal() { return entityData.get(COAL); }
    /** Blocks that can still be travelled on the fuel aboard. */
    public int range() { return entityData.get(RANGE); }

    public boolean hasAnchor() {
        return blocks.entrySet().stream().anyMatch(e -> AnchorBlock.ready(blocks::get, e.getKey(), e.getValue()));
    }

    public void toggleAnchor() {
        if (hasAnchor()) entityData.set(ANCHORED, !isAnchored());
    }

    public float damage() { return entityData.get(DAMAGE); }
    public float heat() { return entityData.get(HEAT); }
    public boolean overheated() { return entityData.get(OVERHEATED); }

    public void setDamage(float value) {
        entityData.set(DAMAGE, Mth.clamp(value, 0, 100));
        if (value >= 100 && !entityData.get(SINKING)) {
            entityData.set(SINKING, true);
            entityData.set(TARGET_Y, floatY - 3);
        }
    }

    /** Average material strength of the ship: tougher hulls take less damage. */
    private float toughness() {
        if (toughness == 0) {
            float total = 0;
            for (BlockState s : blocks.values()) {
                total += s.is(RaftSurvival.IRON_HULL.get()) ? 6 : s.is(RaftSurvival.REINFORCED.get()) ? 3 : 1;
            }
            toughness = Math.max(1, total / Math.max(1, blocks.size()));
        }
        return toughness;
    }

    private int sails = -1;

    private int sails() {
        if (sails < 0) sails = (int) Math.min(4, blocks.values().stream().filter(s -> s.is(RaftSurvival.SAIL.get())).count());
        return sails;
    }

    private void updateHeat(boolean throttle) {
        float heat = heat();
        if (throttle && entityData.get(FUELED) && !overheated()) heat += heatRate;
        else heat -= level().isRainingAt(blockPosition().above(2)) ? 0.2F : 0.1F;
        heat = Mth.clamp(heat, 0, 100);
        entityData.set(HEAT, heat);
        if (heat >= 100) entityData.set(OVERHEATED, true);
        else if (heat < 40) entityData.set(OVERHEATED, false);
    }

    /** Half the widest horizontal reach, used to sample waves. */
    public double radius() {
        if (radius == 0) {
            radius = 1.5F;
            for (BlockPos p : blocks.keySet()) radius = Math.max(radius, Math.max(Math.abs(p.getX()), Math.abs(p.getZ())));
        }
        return radius;
    }

    /** True while nothing under the lowest layer holds the ship up. */
    private boolean airborne() {
        int bottom = Integer.MAX_VALUE;
        for (BlockPos p : hull()) bottom = Math.min(bottom, p.getY());
        double rad = Math.toRadians(getYRot() - baseYaw);
        double cos = Math.cos(rad), sin = Math.sin(rad);
        for (BlockPos rel : hull()) {
            if (rel.getY() != bottom) continue;
            BlockPos at = BlockPos.containing(getX() + rel.getX() * cos - rel.getZ() * sin, getY() + bottom + 0.5,
                    getZ() + rel.getX() * sin + rel.getZ() * cos);
            if (!level().getBlockState(at).isAir()) return false;
        }
        return true;
    }

    /** Storm wind shoves the ship and wobbles its heading unless anchored. */
    private void drift() {
        float storm = level().getThunderLevel(1.0F);
        if (storm < 0.2F) return;
        setDamage(damage() + 0.01F * storm / toughness());
        double wind = level().getGameTime() * 0.0005;
        Vec3 next = position().add(Math.cos(wind) * 0.03 * storm, 0, Math.sin(wind) * 0.03 * storm);
        float yaw = getYRot() + (float) Math.sin(level().getGameTime() * 0.05) * 0.5F * storm;
        if (!fits(next, yaw)) return;
        setYRot(yaw);
        setPos(next.x, next.y, next.z);
    }

    @Override
    public boolean isPickable() { return false; }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < 32;
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        // someone who steps off early is no longer part of the crew
        if (!level().isClientSide && !isRemoved() && !isDriver(passenger)) {
            CompoundTag crew = entityData.get(CREW).copy();
            crew.remove(passenger.getStringUUID());
            entityData.set(CREW, crew);
        }
    }

    @Override
    public boolean shouldRiderSit() { return false; }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        Vec3 local = offset(entityData.get(CREW).getCompound(passenger.getStringUUID()));
        double rad = Math.toRadians(getYRot() - baseYaw);
        double cos = Math.cos(rad), sin = Math.sin(rad);
        move.accept(passenger, getX() + local.x * cos - local.z * sin, getY() + local.y,
                getZ() + local.x * sin + local.z * cos);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpSteps = 3;
    }

    @Override
    public void openCustomInventoryScreen(Player player) {
        HelmMenu.open(player, null, this);
    }

    /** Snap heading and position to the block grid. */
    public void align() {
        speed = 0;
        float yaw = Math.round(getYRot() / 90.0F) * 90.0F;
        double x = Math.floor(getX()) + 0.5, z = Math.floor(getZ()) + 0.5;
        if (!fits(new Vec3(x, getY(), z), yaw)) return;
        setYRot(yaw);
        setPos(x, getY(), z);
        entityData.set(HEADING, yaw);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 from = position();
        float fromYaw = getYRot();
        if (level().isClientSide) {
            float heading = entityData.get(HEADING);
            if (lerpSteps > 0) lerpPositionAndRotationStep(lerpSteps--, lerpX, lerpY, lerpZ, heading, 0);
            else setYRot(heading);
            animate();
        } else {
            Player driver = driver();
            if (driver != null) {
                parked = false;
                steer(driver);
                useFuel();
                if (tickCount % 200 == 0) haulNets();
            } else if (tickCount > 5) {
                entityData.set(BOOST, 0F);
                idle();
            }
            entityData.set(HEADING, getYRot());
        }
        carry(from, fromYaw);
    }

    /** Fishing nets keep catching while the ship is under way. */
    private void haulNets() {
        blocks.forEach((pos, state) -> {
            if (!(state.getBlock() instanceof MachineBlock machine) || machine.kind != MachineKind.FISHING_NET) return;
            CompoundTag tag = blockData.get(pos);
            if (tag == null) return;
            NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(tag, items, level().registryAccess());
            MachineBlockEntity.insert(items, MachineBlockEntity.catchFrom(random));
            tag.remove("Items");
            ContainerHelper.saveAllItems(tag, items, level().registryAccess());
            refresh(pos);
        });
    }

    private void animate() {
        double dx = getX() - xo, dz = getZ() - zo;
        Vec3 forward = Vec3.directionFromRotation(0, getYRot());
        double moving = dx * forward.x + dz * forward.z;
        float down = isAnchored() ? 1 : 0;
        anchorDropO = anchorDrop < 0 ? down : anchorDrop;
        anchorDrop = anchorDrop < 0 ? down : Mth.approach(anchorDrop, down, 0.025F);
        hudSpeed += (float) (Math.hypot(dx, dz) * 20 - hudSpeed) * 0.15F;
        float turn = Mth.wrapDegrees(getYRot() - yRotO);
        wheelO = wheel;
        rollO = roll;
        pitchO = pitch;
        wheel += (-turn * 80 - wheel) * 0.15F;
        bladesO = blades;
        blades += (float) (moving * 140);
        // lean out of turns, lift the bow when speeding up
        float lean = (float) (turn * Math.abs(moving) * 9);
        roll += (lean - roll) * 0.08F;
        float lift = Mth.clamp((float) ((moving - lastSpeed) * 300), -2.5F, 2.5F);
        pitch += (lift - pitch) * 0.08F;
        lastSpeed = moving;
        if (dx * dx + dz * dz > 0.001) wake();
    }

    private void wake() {
        double rad = Math.toRadians(getYRot() - baseYaw);
        double cos = Math.cos(rad), sin = Math.sin(rad);
        for (BlockPos rel : hull()) {
            if (Math.abs(getY() + rel.getY() - (Ships.WATER_LINE - 1)) > 0.6 || random.nextInt(12) != 0) continue;
            double x = getX() + rel.getX() * cos - rel.getZ() * sin + random.nextDouble() - 0.5;
            double z = getZ() + rel.getX() * sin + rel.getZ() * cos + random.nextDouble() - 0.5;
            level().addParticle(ParticleTypes.SPLASH, x, Ships.WATER_LINE, z, 0, 0.05, 0);
        }
    }

    private void steer(LivingEntity driver) {
        // a ship built or carried above the water falls onto it
        if (!entityData.get(SINKING) && airborne() && fits(position().add(0, -0.1, 0), getYRot())) {
            floatY = (float) getY() - 0.1F;
            entityData.set(TARGET_Y, floatY);
            setPos(getX(), floatY, getZ());
            return;
        }
        // overloaded ships go down, repaired ones come back up
        double dy = Mth.clamp(entityData.get(TARGET_Y) - getY(), -0.02, 0.02);
        if (Math.abs(dy) > 0.001 && fits(position().add(0, dy, 0), getYRot())) setPos(getX(), getY() + dy, getZ());
        if (entityData.get(SINKING)) {
            speed = 0;
            return;
        }
        if (isAnchored()) {
            speed = 0;
            return;
        }
        drift();
        updateHeat(driver.zza > 0.5F);
        boolean powered = entityData.get(FUELED) && !overheated();
        double max = Math.min((powered ? 0.25 + entityData.get(BOOST) : 0.1) + 0.03 * sails(), 0.7);
        double target = Mth.clamp(driver.zza, -0.4F, 1.0F) * max;
        speed += Mth.clamp(target - speed, -0.012, 0.012);
        float yaw = getYRot() - Math.signum(driver.xxa) * 1.5F;
        Vec3 next = position().add(Vec3.directionFromRotation(0, yaw).scale(speed));
        if (yaw == getYRot() && speed == 0) return;
        if (!fits(next, yaw)) {
            // ramming something hurts the hull
            if (Math.abs(speed) > 0.15) setDamage(damage() + (float) Math.abs(speed) * 40 / toughness());
            speed = 0;
            return;
        }
        setYRot(yaw);
        setPos(next.x, next.y, next.z);
    }

    private boolean fits(Vec3 origin, float yaw) {
        double rad = Math.toRadians(yaw - baseYaw);
        double cos = Math.cos(rad), sin = Math.sin(rad);
        for (BlockPos rel : hull()) {
            double x = origin.x + rel.getX() * cos - rel.getZ() * sin;
            double z = origin.z + rel.getX() * sin + rel.getZ() * cos;
            BlockPos at = BlockPos.containing(x, origin.y + rel.getY() + 0.5, z);
            if (!level().isLoaded(at) || !Ships.isOpen(level().getBlockState(at))) return false;
        }
        return true;
    }

    // every 40 blocks one engine burns one Oil and one coal
    private void useFuel() {
        if (tickCount % 10 != 1) {
            if (lastPos != null) travelled += position().distanceTo(lastPos);
            lastPos = position();
            return;
        }
        List<BlockPos> running = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockState> e : blocks.entrySet()) {
            if (!(e.getValue().getBlock() instanceof EngineBlock) || !blockData.containsKey(e.getKey())) continue;
            NonNullList<ItemStack> fuel = fuel(blockData.get(e.getKey()));
            if (!fuel.get(0).isEmpty() && !fuel.get(1).isEmpty()) running.add(e.getKey());
        }
        running.sort(Comparator.comparingInt((BlockPos p) -> -engine(p).range));
        if (!running.isEmpty() && travelled >= engine(running.get(0)).range) {
            travelled = 0;
            CompoundTag tag = blockData.get(running.get(0));
            NonNullList<ItemStack> fuel = fuel(tag);
            fuel.get(0).shrink(1);
            fuel.get(1).shrink(1);
            tag.remove("Items");
            ContainerHelper.saveAllItems(tag, fuel, level().registryAccess());
            refresh(running.get(0));
        }
        double boost = running.isEmpty() ? 0 : engine(running.get(0)).boost;
        heatRate = running.isEmpty() ? 0 : engine(running.get(0)).heat;
        for (BlockPos p : connected(blocks, running)) {
            boost += ((PropellerBlock) blocks.get(p).getBlock()).boost;
        }
        int oil = 0, coal = 0;
        double range = 0;
        for (Map.Entry<BlockPos, BlockState> e : blocks.entrySet()) {
            if (!(e.getValue().getBlock() instanceof EngineBlock) || !blockData.containsKey(e.getKey())) continue;
            NonNullList<ItemStack> tank = fuel(blockData.get(e.getKey()));
            oil += tank.get(0).getCount();
            coal += tank.get(1).getCount();
            range += Math.min(tank.get(0).getCount(), tank.get(1).getCount()) * (double) engine(e.getKey()).range;
        }
        entityData.set(OIL, oil);
        entityData.set(COAL, coal);
        entityData.set(RANGE, (int) Math.max(0, range - travelled));
        entityData.set(FUELED, !running.isEmpty());
        entityData.set(BOOST, (float) boost);
        lastPos = position();
    }

    private EngineBlock engine(BlockPos pos) {
        return (EngineBlock) blocks.get(pos).getBlock();
    }

    private NonNullList<ItemStack> fuel(CompoundTag tag) {
        NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, level().registryAccess());
        return items;
    }

    public Map<BlockPos, CompoundTag> blockData() { return blockData; }

    /** Snap to the grid and the nearest quarter turn, then put the blocks back. */
    void disassemble() {
        if (isRemoved()) return;
        int turns = Math.floorMod(Math.round((getYRot() - baseYaw) / 90.0F), 4);
        Rotation rotation = Rotation.values()[turns];
        BlockPos origin = BlockPos.containing(getX(), getY() + 0.5, getZ());
        origin = findSpace(origin, rotation);
        if (origin == null) {
            parked = true;
            speed = 0;
            CompoundTag last = entityData.get(CREW);
            if (last.contains("driver")
                    && ((ServerLevel) level()).getEntity(UUID.fromString(last.getString("driver"))) instanceof Player p) {
                p.displayClientMessage(Component.literal("Tiada ruang. Klik kanan tempat setir untuk naik semula"), true);
            }
            return;
        }

        Map<Entity, Vec3> aboard = new HashMap<>();
        for (Entity e : level().getEntities(this, reach().inflate(1))) {
            if (!(e instanceof ShipEntity) && !e.isPassenger() && stands(e, position(), getYRot())) {
                aboard.put(e, toShip(position(), getYRot(), e.position()));
            }
        }
        for (Entity e : getPassengers()) aboard.put(e, helmSpot());

        List<BlockPos> order = new ArrayList<>(blocks.keySet());
        order.sort(Comparator.comparingInt((BlockPos p) -> p.getY()));
        for (BlockPos rel : order) {
            BlockPos to = origin.offset(rel.rotate(rotation));
            BlockState state = blocks.get(rel).rotate(level(), to, rotation);
            if (state.is(RaftSurvival.WHEEL.get())) {
                state = state.setValue(SteeringWheelBlock.DAMAGE, Mth.clamp(Mth.ceil(damage() / 10), 0, 10));
                state = state.setValue(SteeringWheelBlock.SUNK, Mth.clamp(Math.round(floatY - origin.getY()), 0, 3));
            }
            if (state.getBlock() instanceof AnchorBlock && state.getValue(AnchorBlock.TIED)) {
                state = state.setValue(AnchorBlock.DROPPED, isAnchored());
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
        // put everyone back on the same spot of the deck
        double cos = Math.round(Math.cos(Math.toRadians(turns * 90))), sin = Math.round(Math.sin(Math.toRadians(turns * 90)));
        BlockPos at = origin;
        aboard.forEach((e, local) -> {
            e.stopRiding();
            e.teleportTo(at.getX() + 0.5 + local.x * cos - local.z * sin, at.getY() + local.y + 0.05,
                    at.getZ() + 0.5 + local.x * sin + local.z * cos);
            e.resetFallDistance();
        });
        discard();
    }

    /** A spot where every block fits, or null. */
    private BlockPos findSpace(BlockPos start, Rotation rotation) {
        for (int up = 0; up <= 2; up++) {
            for (int r = 0; r <= 3; r++) {
                for (int x = -r; x <= r; x++) {
                    for (int z = -r; z <= r; z++) {
                        if (Math.max(Math.abs(x), Math.abs(z)) != r) continue;
                        BlockPos origin = start.offset(x, up, z);
                        if (blocks.keySet().stream().allMatch(rel -> isFree(origin.offset(rel.rotate(rotation))))) {
                            return origin;
                        }
                    }
                }
            }
        }
        return null;
    }

    private boolean isFree(BlockPos pos) {
        return !level().isOutsideBuildHeight(pos) && Ships.isOpen(level().getBlockState(pos));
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
        tag.put("crew", entityData.get(CREW));
        tag.putFloat("floatY", floatY);
        tag.putBoolean("parked", parked);
        tag.putBoolean("anchored", isAnchored());
        tag.putFloat("damage", damage());
        tag.putFloat("heat", heat());
        tag.putBoolean("sinking", entityData.get(SINKING));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        readShip(tag.getCompound("ship"));
        parked = tag.getBoolean("parked");
        entityData.set(ANCHORED, tag.getBoolean("anchored"));
        entityData.set(DAMAGE, tag.getFloat("damage"));
        entityData.set(HEAT, tag.getFloat("heat"));
        entityData.set(CREW, tag.getCompound("crew"));
        setFloating(tag.getFloat("floatY"), tag.getBoolean("sinking"));
    }

    // compact format so that very large ships still fit in one packet
    @Override
    public void writeSpawnData(RegistryFriendlyByteBuf buffer) {
        buffer.writeFloat(baseYaw);
        buffer.writeVarInt(blocks.size());
        blocks.forEach((pos, state) -> {
            buffer.writeLong(pos.asLong());
            buffer.writeVarInt(Block.getId(state));
        });
    }

    @Override
    public void readSpawnData(RegistryFriendlyByteBuf buffer) {
        baseYaw = buffer.readFloat();
        int size = buffer.readVarInt();
        blocks.clear();
        for (int i = 0; i < size; i++) {
            BlockPos pos = BlockPos.of(buffer.readLong());
            blocks.put(pos, Block.stateById(buffer.readVarInt()));
        }
    }
}
