package fr.limbbylimb.mixin.client.mc1.mob;

import com.llamalad7.mixinextras.sugar.Local;
import fr.limbbylimb.client.mob.mc1.MobModels;
import fr.limbbylimb.client.render.mc1.EntityFrame;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.layers.EnergySwirlLayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (1.x): the swirl round a charged creeper, a model posed anew, goes with its parts, held or dead
 * ({@link MobModels#poseLayer}), as {@code RenderLayerMixin} does for clothes.
 */
@Mixin(EnergySwirlLayer.class)
public abstract class EnergySwirlLayerMixin {

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/Entity;FFFFFF)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", shift = At.Shift.AFTER))
    private void limbbylimb$poseHeld(CallbackInfo ci, @Local EntityModel<?> model, @Local(argsOnly = true) Entity entity) {
        EntityFrame frame = EntityFrame.of(entity);
        if (frame != null) MobModels.poseLayer(model, frame);
    }
}
