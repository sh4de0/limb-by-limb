package fr.limbbylimb.mixin.client.mc26.mob;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import fr.limbbylimb.client.corpse.Corpses;
import fr.limbbylimb.client.grab.CreeperFuse;
import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (26.x): a creeper in a grabber's hands flashes quicker and quicker ({@link CreeperFuse#flash}, kept in its
 * render state); dead without its head, it is not swollen any more.
 */
@Mixin(CreeperRenderer.class)
public abstract class CreeperRendererMixin {

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/monster/Creeper;Lnet/minecraft/client/renderer/entity/state/CreeperRenderState;F)V", at = @At("TAIL"))
    private void limbbylimb$extract(Creeper creeper, CreeperRenderState state, float partialTick, CallbackInfo ci) {
        ((CreeperFuse.Flashing) state).limbbylimb$setFlash(CreeperFuse.flash(creeper, partialTick));
        if (Corpses.of(creeper) != null) state.swelling = 0.0F;
    }

    @ModifyReturnValue(method = "getWhiteOverlayProgress(Lnet/minecraft/client/renderer/entity/state/CreeperRenderState;)F", at = @At("RETURN"))
    private float limbbylimb$flash(float white, @Local(argsOnly = true) CreeperRenderState state) {
        float flash = ((CreeperFuse.Flashing) state).limbbylimb$flash();
        return Float.isNaN(flash) ? white : flash;
    }
}
