package com.niz.raftsurvival;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The thrown grappling hook: flies out, splashes down, then comes back dragging whatever it caught. */
public class HookEntity extends Entity {
    private static final EntityDataAccessor<Integer> OWNER =
            SynchedEntityData.defineId(HookEntity.class, EntityDataSerializers.INT);
    static final double RANGE = 24, CATCH = 1.3;
    private static final int REST = 8;   // ticks it floats before coming back

    private final List<Entity> caught = new ArrayList<>();
    private boolean returning;
    private int rest = -1;
    private Player thrower;   // server side; clients go by the synced id

    public HookEntity(EntityType<?> type, Level level) {
        super(type, level);
        noCulling = true;
    }

    void launch(Player player, float power) {
        thrower = player;
        entityData.set(OWNER, player.getId());
        setPos(player.getEyePosition().add(0, -0.2, 0));
        setDeltaMovement(player.getLookAngle().scale(0.5 + 0.9 * power));
    }

    public Player owner() {
        if (!level().isClientSide) return thrower != null && !thrower.isRemoved() && thrower.level() == level() ? thrower : null;
        return level().getEntity(entityData.get(OWNER)) instanceof Player p ? p : null;
    }

    void recall() { returning = true; }

    /** The hook this player has out, or null. */
    static HookEntity of(Player player) {
        var found = player.level().getEntitiesOfClass(HookEntity.class,
                player.getBoundingBox().inflate(RANGE * 2), h -> h.owner() == player);
        return found.isEmpty() ? null : found.get(0);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        Player owner = owner();
        if (owner == null || !owner.isAlive() || distanceTo(owner) > RANGE * 2 || tickCount > 400
                || !(owner.getMainHandItem().is(RaftSurvival.HOOK.get()) || owner.getOffhandItem().is(RaftSurvival.HOOK.get()))) {
            discard();
            return;
        }
        if (returning) reel(owner);
        else fly(owner);
        if (!isRemoved()) drag();
    }

    private void fly(Player owner) {
        if (rest >= 0) {
            if (--rest < 0) returning = true;
            return;
        }
        Vec3 velocity = getDeltaMovement().add(0, -0.05, 0);
        setDeltaMovement(velocity);
        Vec3 next = position().add(velocity);
        var at = net.minecraft.core.BlockPos.containing(next);
        if (level().getFluidState(at).is(FluidTags.WATER)) {
            setPos(next.x, at.getY() + 0.9, next.z);
            rest = REST;
            level().playSound(null, at, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.PLAYERS, 0.6F, 1.0F);
        } else if (!level().noCollision(this, getBoundingBox().move(velocity)) || distanceTo(owner) > RANGE) {
            returning = true;
        } else {
            setPos(next);
        }
    }

    private void reel(Player owner) {
        Vec3 to = owner.position().add(0, 1, 0).subtract(position());
        if (to.length() < 1.3) {
            deliver(owner);
            return;
        }
        // skim the water until close, so that it drags things along the surface
        boolean skim = to.horizontalDistance() > 3 && level().getFluidState(blockPosition()).is(FluidTags.WATER);
        Vec3 way = skim ? new Vec3(to.x, 0, to.z) : to;
        setPos(position().add(way.normalize().scale(Math.min(0.55, way.length()))));
        if (tickCount % 6 == 0) {
            level().playSound(null, blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 0.25F, 1.2F);
        }
    }

    /** Catches anything floating or dropped that it touches, and pulls it along. */
    private void drag() {
        for (Entity e : level().getEntities(this, getBoundingBox().inflate(CATCH),
                e -> e instanceof Flotsam || e instanceof ItemEntity)) {
            if (!caught.contains(e)) caught.add(e);
        }
        caught.removeIf(Entity::isRemoved);
        for (Entity e : caught) {
            e.setPos(position().add(0, -0.2, 0));
            e.setDeltaMovement(Vec3.ZERO);
            if (e instanceof Flotsam thing) thing.dragged();
        }
    }

    private void deliver(Player owner) {
        for (Entity e : caught) {
            if (e.isRemoved()) continue;
            if (e instanceof Flotsam thing) {
                thing.collect(owner);
            } else if (e instanceof ItemEntity item) {
                ItemStack stack = item.getItem().copy();
                if (!owner.getInventory().add(stack)) owner.drop(stack, false);
                item.discard();
            }
        }
        discard();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(OWNER, 0);
    }

    // never saved: a hook only lives while it is being thrown
    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
