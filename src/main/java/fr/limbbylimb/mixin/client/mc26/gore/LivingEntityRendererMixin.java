package fr.limbbylimb.mixin.client.mc26.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.limbbylimb.client.gore.GoreTuning;
import fr.limbbylimb.client.gore.TearEffects;
import fr.limbbylimb.client.gore.mc26.Stumps;
import fr.limbbylimb.client.grab.mc26.GrabPose;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (26.x): a player's (or mannequin's) body jolts when a limb is torn off
 * ({@link TearEffects#jolt}, turning the whole model about the hips, its layers and stumps with it), and
 * the stumps of its missing limbs are submitted with it ({@link Stumps}), right after vanilla posed the
 * model for its layers. A held player then swings and leans about the grip ({@link GrabPose#tilt}): after
 * the jolt (injectors at the same point run in the order they are written), as the grab's scene expects.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {

    @Unique
    private final float[] limbbylimb$jolt = new float[2];

    @Inject(method = "setupRotations", at = @At("TAIL"))
    private void limbbylimb$jolt(LivingEntityRenderState state, PoseStack poseStack, float bodyRot, float entityScale, CallbackInfo ci) {
        if (!(state instanceof AvatarRenderState avatar) || !TearEffects.jolt(avatar.id, state.ageInTicks, limbbylimb$jolt)) return;
        // Turned about the hips. Here (before the model's flip) x points to the body's right, z to its back.
        float pivot = GoreTuning.JOLT_PIVOT_HEIGHT;
        poseStack.translate(0.0F, pivot, 0.0F);
        poseStack.rotateDegrees(Axis.ZP, limbbylimb$jolt[0]);
        poseStack.rotateDegrees(Axis.XP, limbbylimb$jolt[1]);
        poseStack.translate(0.0F, -pivot, 0.0F);
    }

    @Inject(method = "setupRotations", at = @At("TAIL"))
    private void limbbylimb$heldTilt(LivingEntityRenderState state, PoseStack poseStack, float bodyRot, float entityScale, CallbackInfo ci) {
        if (state instanceof AvatarRenderState avatar) GrabPose.tilt(avatar, poseStack);
    }

    @Inject(method = "submit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Ljava/lang/Object;)V",
            shift = At.Shift.AFTER))
    private void limbbylimb$stumps(LivingEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera,
                                 CallbackInfo ci) {
        if (state instanceof AvatarRenderState avatar && ((LivingEntityRenderer<?, ?, ?>) (Object) this).getModel() instanceof PlayerModel model) {
            Stumps.submit(avatar, model, poseStack, collector);
        }
    }
}
