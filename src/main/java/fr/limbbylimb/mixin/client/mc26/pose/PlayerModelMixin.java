package fr.limbbylimb.mixin.client.mc26.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.limbbylimb.client.pose.mc26.BentLimbs;
import fr.limbbylimb.client.pose.LimbPose;
import fr.limbbylimb.client.pose.mc26.LimbPoses;
import fr.limbbylimb.client.grab.mc26.GrabPose;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (26.x): the player model (and the armour models, also player models) poses
 * its limbs after vanilla's pose: a held player's from their grab ({@link GrabPose#poseHeld}), then
 * everyone's from the render state's {@link LimbPose}, and an item held in a bent
 * arm follows the forearm. Both run when the model is posed, at submission and again when drawn.
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void limbbylimb$poseLimbs(AvatarRenderState state, CallbackInfo ci) {
        GrabPose.poseHeld((PlayerModel) (Object) this, state);
        BentLimbs.pose((PlayerModel) (Object) this, LimbPoses.of(state));
    }

    @Inject(method = "translateToHand(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
            at = @At("TAIL"))
    private void limbbylimb$handOnForearm(AvatarRenderState state, HumanoidArm arm, PoseStack poseStack, CallbackInfo ci) {
        BentLimbs.toForearm(LimbPoses.of(state), arm, poseStack);
    }
}
