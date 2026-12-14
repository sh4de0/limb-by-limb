package fr.limbbylimb.mixin.client.mc1.mob;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.limbbylimb.client.mob.ModelChanges;
import fr.limbbylimb.client.mob.mc1.MobModels;
import fr.limbbylimb.client.render.mc1.EntityFrame;
import net.minecraft.client.model.HierarchicalModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Client side, every loader (1.x): a mob's model that is not a humanoid one (an illager's) is drawn
 * without its missing parts ({@link MobModels#draw}), then shown whole again for the next mob that shares
 * it. The humanoid models' counterpart is {@code pose.AgeableListModelMixin}. Twin of {@code mc26.mob.ModelFeatureRendererMixin}.
 */
@Mixin(HierarchicalModel.class)
public abstract class HierarchicalModelMixin {

    //? if >=1.21 {
    @WrapMethod(method = "renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V")
    private void limbbylimb$mobParts(PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color, Operation<Void> original) {
        limbbylimb$mobParts(() -> original.call(poseStack, buffer, light, overlay, color));
    }
    //?} else {
    /*@WrapMethod(method = "renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V")
    private void limbbylimb$mobParts(PoseStack poseStack, VertexConsumer buffer, int light, int overlay, float red, float green, float blue,
                                     float alpha, Operation<Void> original) {
        limbbylimb$mobParts(() -> original.call(poseStack, buffer, light, overlay, red, green, blue, alpha));
    }
    *///?}

    @Unique
    private void limbbylimb$mobParts(Runnable vanilla) {
        EntityFrame frame = EntityFrame.current();
        ModelChanges changes = frame == null ? null : MobModels.draw((HierarchicalModel<?>) (Object) this, frame);
        try {
            vanilla.run();
        } finally {
            if (changes != null) changes.undo();
        }
    }
}
