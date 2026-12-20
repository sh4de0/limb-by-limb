package fr.limbbylimb.mixin.client;

import fr.limbbylimb.client.gore.SplitRemains;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client side, every loader: a body split in half is not drawn once its halves lie on the ground: they
 * are drawn on their own ({@link SplitRemains}), and the body, about to die, would show whole.
 */
@Mixin(EntityRenderer.class)
public abstract class HiddenBodyMixin {

    //? if >=26.1 {
    /*@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void limbbylimb$splitBody(Entity entity, Frustum frustum, double x, double y, double z, float partialTick,
                                      CallbackInfoReturnable<Boolean> cir) {
        if (SplitRemains.hides(entity)) cir.setReturnValue(false);
    }
    *///?} else {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void limbbylimb$splitBody(Entity entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
        if (SplitRemains.hides(entity)) cir.setReturnValue(false);
    }
    //?}
}
