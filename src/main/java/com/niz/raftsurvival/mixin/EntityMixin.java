package com.niz.raftsurvival.mixin;

import com.niz.raftsurvival.ShipEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Makes the deck of an assembled ship solid. It only trims the result of the game's own collision,
 * so it can live next to mods such as Lithium that replace the insides of that method.
 */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "collide", at = @At("RETURN"), cancellable = true)
    private void raftsurvival$decks(Vec3 wanted, CallbackInfoReturnable<Vec3> result) {
        Vec3 allowed = result.getReturnValue();
        Vec3 trimmed = ShipEntity.collideDecks((Entity) (Object) this, allowed);
        if (trimmed != allowed) result.setReturnValue(trimmed);
    }
}
