package fr.limbbylimb.mixin;

import fr.limbbylimb.grab.GrabGeometry;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Both sides, every loader and version: a player carrying a player holds them (only a grab mounts a
 * player on another, {@code server.Grabs}). The one held is placed in front of the grabber, facing
 * them, at their hands' height ({@link GrabGeometry#heldFeet}), the same on the server and every client;
 * let go, they are put down where they were held, unless that is inside a block.
 */
@Mixin(Entity.class)
public abstract class EntityMixin {

    @Inject(method = "positionRider(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity$MoveFunction;)V",
            at = @At("HEAD"), cancellable = true)
    private void limbbylimb$holdInFront(Entity passenger, Entity.MoveFunction move, CallbackInfo ci) {
        if (!((Object) this instanceof Player grabber) || !(passenger instanceof Player)) return;
        Vec3 feet = GrabGeometry.heldFeet(grabber.position(), grabber.getYRot(), grabber.getScale());
        move.accept(passenger, feet.x, feet.y, feet.z);
        ci.cancel();
    }

    @Inject(method = "getDismountLocationForPassenger", at = @At("HEAD"), cancellable = true)
    private void limbbylimb$letDownWhereHeld(LivingEntity passenger, CallbackInfoReturnable<Vec3> cir) {
        if ((Object) this instanceof Player && passenger instanceof Player && passenger.level().noCollision(passenger, passenger.getBoundingBox())) {
            cir.setReturnValue(passenger.position());
        }
    }
}
