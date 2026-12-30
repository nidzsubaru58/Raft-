package com.niz.raftsurvival;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** Something floating with the current: a cargo crate, or a piece of rubbish. */
public class Flotsam extends Entity {
    private static final EntityDataAccessor<ItemStack> ITEM =
            SynchedEntityData.defineId(Flotsam.class, EntityDataSerializers.ITEM_STACK);
    private static final int LIFE = 3600;
    private Player hookedBy;

    public Flotsam(EntityType<?> type, Level level) {
        super(type, level);
    }

    public ItemStack item() { return entityData.get(ITEM); }
    void setItem(ItemStack stack) { entityData.set(ITEM, stack); }
    public boolean isCrate() { return item().is(RaftSurvival.MACHINES.get(MachineKind.CARGO_CRATE.ordinal()).asItem()); }

    void hook(Player player) { hookedBy = player; }

    /** Flies to whoever threw the hook, with a line of sparks as the rope. */
    private void reel() {
        if (!hookedBy.isAlive() || hookedBy.level() != level() || distanceTo(hookedBy) > GrapplingHookItem.RANGE * 2) {
            hookedBy = null;
            return;
        }
        var to = hookedBy.position().add(0, 0.8, 0).subtract(position());
        if (to.length() < 1.2) {
            collect(hookedBy);
            return;
        }
        setPos(position().add(to.normalize().scale(0.6)));
        if (level() instanceof net.minecraft.server.level.ServerLevel server) {
            var hand = hookedBy.position().add(0, 1.1, 0);
            for (double t = 0; t < 1; t += 0.1) {
                var p = hand.lerp(position().add(0, 0.3, 0), t);
                server.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, p.x, p.y, p.z, 1, 0, 0, 0, 0);
            }
        }
    }

    static ItemStack randomFind(RandomSource random) {
        if (random.nextInt(6) == 0) {
            return new ItemStack(RaftSurvival.MACHINES.get(MachineKind.CARGO_CRATE.ordinal()).asItem());
        }
        Item scrap = RaftSurvival.SCRAP.get(), plastic = RaftSurvival.PLASTIC.get(),
                wood = RaftSurvival.DRIFTWOOD.get(), fiber = RaftSurvival.FIBER.get();
        // materials are listed twice so that they turn up more often than plain rubbish
        Item[] rubbish = {scrap, scrap, plastic, plastic, wood, wood, fiber, fiber, Items.KELP, Items.SEAGRASS,
                Items.STRING, Items.STICK, Items.OAK_PLANKS, Items.SPRUCE_PLANKS, Items.BOWL, Items.GLASS_BOTTLE, Items.BAMBOO};
        return new ItemStack(rubbish[random.nextInt(rubbish.length)], 1 + random.nextInt(2));
    }

    /** What is inside a crate: mostly junk, sometimes useful, rarely good. */
    static List<ItemStack> crateLoot(RandomSource random) {
        int luck = random.nextInt(100);
        Item[] pool = luck < 50 ? new Item[] {Items.KELP, Items.STICK, Items.ROTTEN_FLESH, Items.BOWL, Items.DEAD_BUSH, RaftSurvival.FIBER.get(), RaftSurvival.DRIFTWOOD.get()}
                : luck < 90 ? new Item[] {Items.OAK_PLANKS, Items.STRING, Items.COD, Items.COAL, Items.GLASS_BOTTLE, RaftSurvival.SCRAP.get(), RaftSurvival.PLASTIC.get()}
                : new Item[] {Items.IRON_INGOT, Items.COPPER_INGOT, Items.COAL, Items.BREAD, RaftSurvival.OIL.get(), RaftSurvival.COIL.get(), RaftSurvival.SCRAP.get()};
        List<ItemStack> loot = new ArrayList<>();
        int rolls = 2 + random.nextInt(3);
        for (int i = 0; i < rolls; i++) {
            loot.add(new ItemStack(pool[random.nextInt(pool.length)], 1 + random.nextInt(3)));
        }
        return loot;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (hookedBy == null && (tickCount > LIFE || !level().getFluidState(blockPosition().below()).is(net.minecraft.tags.FluidTags.WATER)
                && !level().getFluidState(blockPosition()).is(net.minecraft.tags.FluidTags.WATER))) {
            discard();
            return;
        }
        if (hookedBy != null) {
            reel();
            return;
        }
        var way = Drift.current(level().getGameTime());
        var next = position().add(way.getStepX() * 0.04, 0, way.getStepZ() * 0.04);
        // bumping into a raft, a ship or the shore just stops it, so it can be grabbed
        var ahead = getBoundingBox().move(next.subtract(position()));
        ShipEntity ship = ShipEntity.touching(level(), ahead);
        if (ship == null) {
            if (level().noCollision(this, ahead)) setPos(next.x, next.y, next.z);
        } else if (ShipEntity.touching(level(), getBoundingBox()) == ship) {
            // the ship sailed into it: shove it out to the side
            var away = position().subtract(ship.position()).multiply(1, 0, 1).normalize().scale(0.15);
            setPos(position().add(away));
        }
    }

    private void collect(Player player) {
        if (level().isClientSide || isRemoved() || item().isEmpty()) return;
        List<ItemStack> loot = isCrate() ? crateLoot(random) : List.of(item().copy());
        for (ItemStack stack : loot) {
            if (!player.getInventory().add(stack)) player.drop(stack, false);
        }
        level().playSound(null, blockPosition(), isCrate() ? SoundEvents.BARREL_OPEN : SoundEvents.ITEM_PICKUP,
                SoundSource.PLAYERS, 0.6F, 1.0F);
        discard();
    }

    /** Rubbish is picked up by touching it; crates have to be opened. */
    @Override
    public void playerTouch(Player player) {
        if (!isCrate() && !player.isSpectator()) collect(player);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        collect(player);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof Player player) collect(player);
        return true;
    }

    @Override
    public boolean isPickable() { return !isRemoved(); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ITEM, ItemStack.EMPTY);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setItem(ItemStack.parseOptional(registryAccess(), tag.getCompound("item")));
        tickCount = tag.getInt("age");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (!item().isEmpty()) tag.put("item", item().save(registryAccess()));
        tag.putInt("age", tickCount);
    }
}
