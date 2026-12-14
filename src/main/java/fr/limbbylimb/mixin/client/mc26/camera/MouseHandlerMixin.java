package fr.limbbylimb.mixin.client.mc26.camera;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.limbbylimb.client.camera.VictimCamera;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Client side, every loader (26.x): the mouse does not turn the player while their camera watches their
 * own head torn off ({@link VictimCamera}).
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {

    @WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void limbbylimb$lockView(LocalPlayer player, double yaw, double pitch, Operation<Void> original) {
        if (!VictimCamera.isActive()) original.call(player, yaw, pitch);
    }
}
