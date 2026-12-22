package fr.limbbylimb.mixin.client.mc1;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import fr.limbbylimb.client.body.mc1.FirstPersonBody;
import fr.limbbylimb.client.corpse.Corpses;
import fr.limbbylimb.client.grab.GrabClient;
import fr.limbbylimb.client.render.ClientTime;
import fr.limbbylimb.client.render.mc1.EntityFrame;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (1.x): where the game draws the level, the first-person body's place is known
 * before any entity is drawn ({@link FirstPersonBody#beginFrame}), and the camera's own player is drawn
 * in first person too ({@link FirstPersonBody#shows}): the game leaves the camera's entity out unless the
 * camera is detached, that test is the one widened (it is only asked of the camera's entity). The
 * level's entities, drawn one by one, are told apart from those of a screen ({@link EntityFrame#setInLevel}).
 * Twin of {@code mc26.body.LevelExtractorMixin}.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void limbbylimb$beginFrame(CallbackInfo ci, @Local(argsOnly = true) Camera camera) {
        FirstPersonBody.beginFrame(camera);
        Corpses.beginFrame(ClientTime.partialTick());
        GrabClient.handOver(ClientTime.partialTick());
    }

    @ModifyExpressionValue(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;isDetached()Z"))
    private boolean limbbylimb$keepOwnBody(boolean detached, @Local(argsOnly = true) Camera camera) {
        return detached || FirstPersonBody.shows(camera.getEntity(), camera);
    }

    @Inject(method = "renderEntity", at = @At("HEAD"))
    private void limbbylimb$levelEntity(CallbackInfo ci) {
        EntityFrame.setInLevel(true);
    }

    @Inject(method = "renderEntity", at = @At("TAIL"))
    private void limbbylimb$levelEntityDone(CallbackInfo ci) {
        EntityFrame.setInLevel(false);
    }
}
