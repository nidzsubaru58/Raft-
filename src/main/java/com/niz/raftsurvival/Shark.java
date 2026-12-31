package com.niz.raftsurvival;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidType;

/** Circles whoever is at sea, then charges: bites swimmers and rams ships. It never breaks blocks. */
public class Shark extends Mob {
    private static final byte BITE = 4;
    private static final EntityDataAccessor<Boolean> HUNTING =
            SynchedEntityData.defineId(Shark.class, EntityDataSerializers.BOOLEAN);
    int biteTicks;                // client: counts down while the jaws snap
    private float heading;        // where it idles towards when nobody is about
    static final double DEPTH = Ships.WATER_LINE - 0.75;
    private int wait = 160;       // ticks of circling before the next charge
    private int turn = 1;

    public Shark(EntityType<? extends Shark> type, Level level) {
        super(type, level);
        setNoGravity(true);
        turn = random.nextBoolean() ? 1 : -1;
        heading = random.nextFloat() * 360;
    }

    static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.ATTACK_DAMAGE, 5)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }

    @Override
    public boolean canDrownInFluidType(FluidType type) { return false; }

    @Override
    public void travel(Vec3 input) {}   // it steers itself

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HUNTING, false);
    }

    boolean hunting() { return entityData.get(HUNTING); }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == BITE) biteTicks = 12;
        else super.handleEntityEvent(id);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (biteTicks > 0) biteTicks--;
            return;
        }
        if (!isAlive()) return;
        if (level().getDifficulty() == Difficulty.PEACEFUL) {
            discard();
            return;
        }
        if (!water(position())) {
            // out of the sea: drop until it is back in
            if (level().getBlockState(blockPosition().below()).getCollisionShape(level(), blockPosition().below()).isEmpty()) {
                setPos(getX(), getY() - 0.25, getZ());
            }
            return;
        }
        // survival players are hunted; creative players are only circled
        Player prey = level().getNearestPlayer(getX(), getY(), getZ(), 48,
                p -> p.isAlive() && !p.isSpectator() && !((Player) p).isCreative());
        boolean angry = prey != null;
        if (prey == null) prey = level().getNearestPlayer(this, 32);
        if (prey != null && prey.isSpectator()) prey = null;
        if (prey == null) {
            entityData.set(HUNTING, false);
            wander();
            if (tickCount > 200 && level().getNearestPlayer(this, 96) == null) discard();
            return;
        }
        ShipEntity ship = nearShip(prey);
        boolean swimming = prey.isInWater() && !prey.isPassenger();
        boolean charging = angry && wait <= 0;
        entityData.set(HUNTING, charging);
        Vec3 goal;
        if (!charging) {
            if (wait > 0) wait--;
            // circle at a distance
            double angle = Math.atan2(getZ() - prey.getZ(), getX() - prey.getX()) + 0.35 * turn;
            double wide = ship == null ? 8 : ship.radius() + 6;
            goal = new Vec3(prey.getX() + Math.cos(angle) * wide, getY(), prey.getZ() + Math.sin(angle) * wide);
        } else {
            goal = new Vec3(prey.getX(), getY(), prey.getZ());
            if (swimming && distanceToSqr(prey) < 3.5) {
                bite(prey);
            } else if (!swimming && ship != null && ship.distanceToHull(getX(), getZ()) < 1.2) {
                ram(ship);
            } else if (--wait < -200) {
                wait = 120;   // cannot reach it, go round again
            }
        }
        if (!swim(goal, charging ? 0.32 : 0.18)) turn = -turn;
    }

    /** Cruises about, turning away from the shore. */
    private void wander() {
        if (random.nextInt(60) == 0) heading += random.nextInt(121) - 60;
        double a = Math.toRadians(heading);
        if (!swim(position().add(-Math.sin(a) * 4, 0, Math.cos(a) * 4), 0.1)) heading += 100 + random.nextInt(100);
    }

    private boolean water(Vec3 at) {
        return level().getFluidState(BlockPos.containing(at)).is(FluidTags.WATER);
    }

    /** A little under the surface of whatever water it is in. */
    private double depth() {
        BlockPos.MutableBlockPos p = blockPosition().mutable();
        for (int i = 0; i < 12 && level().getFluidState(p.above()).is(FluidTags.WATER); i++) p.move(0, 1, 0);
        return p.getY() + 0.25;
    }

    /** One stroke towards the goal; false if land is in the way. */
    private boolean swim(Vec3 goal, double speed) {
        Vec3 way = goal.subtract(position()).multiply(1, 0, 1);
        if (way.lengthSqr() < 0.01) return true;
        Vec3 step = way.normalize().scale(speed);
        float yaw = (float) Math.toDegrees(Math.atan2(-step.x, step.z));
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
        double y = getY() + Math.max(-0.08, Math.min(0.08, depth() - getY()));
        Vec3 next = new Vec3(getX() + step.x, y, getZ() + step.z);
        if (!water(next)) return false;
        setPos(next);
        return true;
    }

    private ShipEntity nearShip(Player prey) {
        for (ShipEntity ship : ShipEntity.on(level())) {
            if (ship.distanceToHull(prey.getX(), prey.getZ()) < 2) return ship;
        }
        return null;
    }

    void bite(Player prey) {
        prey.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
        level().broadcastEntityEvent(this, BITE);
        playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1.0F, 0.5F);
        retreat();
    }

    void ram(ShipEntity ship) {
        ship.setDamage(ship.damage() + 4);
        if (random.nextInt(4) == 0) ship.leak();
        level().broadcastEntityEvent(this, BITE);
        playSound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.8F, 0.6F);
        retreat();
    }

    private void retreat() {
        wait = 160 + random.nextInt(160);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit) retreat();
        return hit;
    }

    /** Called by the sea current tick: now and then a shark turns up near someone on the ocean. */
    static void trySpawn(net.minecraft.server.level.ServerLevel level, Player player) {
        if (level.getDifficulty() == Difficulty.PEACEFUL || player.isCreative() || level.random.nextInt(4) != 0) return;
        if (!level.getEntitiesOfClass(Shark.class, player.getBoundingBox().inflate(64)).isEmpty()) return;
        double angle = level.random.nextDouble() * Math.PI * 2;
        var at = net.minecraft.core.BlockPos.containing(player.getX() + Math.cos(angle) * 24, Ships.WATER_LINE - 1,
                player.getZ() + Math.sin(angle) * 24);
        if (!level.isLoaded(at) || !level.getFluidState(at).isSource()) return;
        Shark shark = RaftSurvival.SHARK.get().create(level);
        if (shark == null) return;
        shark.moveTo(at.getX() + 0.5, DEPTH, at.getZ() + 0.5, 0, 0);
        level.addFreshEntity(shark);
    }
}
