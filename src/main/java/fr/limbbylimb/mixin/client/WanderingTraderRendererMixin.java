package fr.limbbylimb.mixin.client;

import fr.limbbylimb.client.mob.SeparateArms;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.WanderingTraderRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader: a wandering trader is drawn with a villager's model of its own, but its texture has a veil where a
 * villager has its bare jaw: its hands are cut out elsewhere ({@link SeparateArms.Hands#CUFFED}).
 */
@Mixin(WanderingTraderRenderer.class)
public abstract class WanderingTraderRendererMixin {

    @SuppressWarnings("rawtypes")
    @Inject(method = "<init>", at = @At("TAIL"))
    private void limbbylimb$cuffs(CallbackInfo ci) {
        if (((LivingEntityRenderer) (Object) this).getModel() instanceof SeparateArms.Holder model) {
            model.limbbylimb$setSeparateArms(SeparateArms.grown(SeparateArms.Hands.CUFFED, 64.0F));
        }
    }
}
