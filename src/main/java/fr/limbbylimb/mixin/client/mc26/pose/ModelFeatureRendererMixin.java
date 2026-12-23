package fr.limbbylimb.mixin.client.mc26.pose;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.limbbylimb.client.corpse.mc26.CorpseStates;
import fr.limbbylimb.client.gore.mc26.Stumps;
import fr.limbbylimb.client.grab.mc26.GrabPose;
import fr.limbbylimb.client.mob.ModelChanges;
import fr.limbbylimb.client.pose.BentBody;
import fr.limbbylimb.client.pose.mc26.BentLimbs;
import fr.limbbylimb.client.pose.LimbPose;
import fr.limbbylimb.client.pose.mc26.LimbPoses;
import fr.limbbylimb.limb.Limb;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Client side, every loader (26.x): a player model with posed limbs is drawn by vanilla without them,
 * then they are drawn bent at the elbow or knee ({@link BentLimbs}), a corpse's too, and folded at its waist ({@link BentBody}); a player being split in half is drawn
 * without the head and torso the mod draws cut apart ({@link GrabPose#hideSplit}). Where every entity model is drawn,
 * right after it was posed.
 */
@Mixin(ModelFeatureRenderer.class)
public abstract class ModelFeatureRendererMixin {

    @WrapOperation(method = "prepareModel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/Model;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    private void limbbylimb$bentLimbs(Model<?> model, PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color,
                                    Operation<Void> original, @Local(argsOnly = true) ModelFeatureRenderer.Submit<?> submit) {
        if (!(model instanceof PlayerModel player) || !(submit.state() instanceof AvatarRenderState state)) {
            original.call(model, poseStack, buffer, light, overlay, color);
            return;
        }
        // Split in half, the head and torso are drawn cut apart by the mod.
        ModelChanges split = GrabPose.hideSplit(state, player.head, player.body);
        // Half torn off, a limb too.
        split = GrabPose.hideTorn(state, player, limb -> BentLimbs.part(player, limb), split);
        // A corpse, folded where it lies so.
        BentBody corpse = BentBody.hide(CorpseStates.of(state).bends(), limb -> BentLimbs.part(player, limb), limb -> BentLimbs.part(player, limb), player.body);
        LimbPose pose = LimbPoses.of(state);
        if (!pose.changesModel() && corpse == null) {
            try {
                original.call(model, poseStack, buffer, light, overlay, color);
            } finally {
                if (split != null) limbbylimb$worn(split, player, state, submit, poseStack, buffer, light, overlay, color);
            }
            return;
        }
        boolean[] hidden = new boolean[Limb.values().length];
        boolean bent = BentLimbs.hideBent(player, pose, hidden);
        try {
            original.call(model, poseStack, buffer, light, overlay, color);
        } finally {
            if (bent) BentLimbs.drawBent(player, pose, hidden, poseStack, buffer, light, overlay, color);
            if (corpse != null) corpse.draw(player.root(), poseStack, buffer, light, overlay, color);
            if (split != null) limbbylimb$worn(split, player, state, submit, poseStack, buffer, light, overlay, color);
        }
    }

    /** The hidden parts shown again, and drawn cut apart if this is not the player's own model but something worn. */
    @Unique
    private static void limbbylimb$worn(ModelChanges split, PlayerModel player, AvatarRenderState state, ModelFeatureRenderer.Submit<?> submit,
                                        PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color) {
        split.undo();
        // Texels moved into an atlas (an armour trim's) cannot be drawn again on their own.
        Stumps.submitWorn(state, player, submit.uvMapping() == null ? submit.renderType() : null, poseStack, buffer, light, overlay, color);
    }
}
