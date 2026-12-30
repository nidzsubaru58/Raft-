package com.niz.raftsurvival.mixin;

import com.niz.raftsurvival.ShipEntity;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Makes the deck of an assembled ship solid, so anything can walk on it. */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Redirect(method = "collide", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<VoxelShape> raftsurvival$decks(Level level, Entity self, AABB box) {
        return ShipEntity.addDecks(level, self, box, level.getEntityCollisions(self, box));
    }
}
