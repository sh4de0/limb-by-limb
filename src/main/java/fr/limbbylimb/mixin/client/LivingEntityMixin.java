package fr.limbbylimb.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.limbbylimb.client.handicap.HandicapMovement;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Client side, every loader and version: where {@code LivingEntity.aiStep} jumps and travels, and where
 * the travel on foot ({@code handleRelativeFrictionAndCalculateMovement}, the ground and air path) moves
 * the entity, the local player's missing legs change what vanilla does ({@link HandicapMovement}). Other
 * entities go through untouched.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    @Shadow
    protected boolean jumping;

    @WrapOperation(method = "aiStep",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;travel(Lnet/minecraft/world/phys/Vec3;)V"))
    private void limbbylimb$travel(LivingEntity self, Vec3 input, Operation<Void> original) {
        original.call(self, HandicapMovement.beforeTravel(self, input, jumping));
        HandicapMovement.afterTravel();
    }

    @WrapOperation(method = "aiStep",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;jumpFromGround()V"))
    private void limbbylimb$jumpFromGround(LivingEntity self, Operation<Void> original) {
        HandicapMovement.jump(self, () -> original.call(self));
    }

    @WrapOperation(method = "handleRelativeFrictionAndCalculateMovement",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
    private void limbbylimb$move(LivingEntity self, MoverType type, Vec3 movement, Operation<Void> original) {
        original.call(self, type, HandicapMovement.limitMove(self, movement));
    }
}
