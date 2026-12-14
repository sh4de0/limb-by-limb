package fr.limbbylimb.mixin.client.mc26.grab;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.limbbylimb.client.grab.GrabClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (26.x): the view of a player in a grab, holding or held, rolls a little
 * while a limb is pulled and kicks at the snap ({@link GrabClient#cameraRoll}), next to vanilla's tilt
 * when hurt.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

    @Inject(method = "bobHurt", at = @At("TAIL"))
    private void limbbylimb$grabShake(CameraRenderState camera, PoseStack poseStack, CallbackInfo ci) {
        float roll = GrabClient.cameraRoll(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
        if (roll != 0.0F) poseStack.rotateDegrees(Axis.ZP, roll);
    }
}
