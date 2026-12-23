package fr.limbbylimb.mixin.client;

import fr.limbbylimb.client.mob.SeparateArms;
import fr.limbbylimb.limb.Limb;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.WitchModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >=26.1 {
/*import fr.limbbylimb.client.mob.mc26.MobLimbs;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.injection.Coerce;
*///?} else {
import fr.limbbylimb.client.mob.mc1.MobLimbs;
import net.minecraft.world.entity.Entity;
//?}

/**
 * Client side, every loader: the villagers' and the witch's models get two arms of their own ({@link SeparateArms}), beside their
 * crossed ones, posed each time vanilla poses the rest. Before 26.1 the witch's model is a villager's.
 */
//? if >=26.1 {
/*@Mixin({VillagerModel.class, WitchModel.class})
*///?} else {
@Mixin(VillagerModel.class)
//?}
public abstract class VillagerModelMixin implements SeparateArms.Holder {

    // Not shadowed: a mixin of several classes cannot.
    @Unique
    private ModelPart limbbylimb$head;
    @Unique
    private ModelPart limbbylimb$rightLeg;
    @Unique
    private ModelPart limbbylimb$leftLeg;
    @Unique
    private SeparateArms limbbylimb$arms;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void limbbylimb$separateArms(ModelPart root, CallbackInfo ci) {
        limbbylimb$head = root.getChild("head");
        limbbylimb$rightLeg = root.getChild("right_leg");
        limbbylimb$leftLeg = root.getChild("left_leg");
        if (root.hasChild("arms") && root.getChild("arms").hasChild("right_hand")) limbbylimb$arms = SeparateArms.baby();
        else limbbylimb$arms = SeparateArms.grown(SeparateArms.Hands.SKIN, (Object) this instanceof WitchModel ? 128.0F : 64.0F);
    }

    //? if >=26.1 {
    /*@Inject(method = {"setupAnim(Lnet/minecraft/client/renderer/entity/state/VillagerRenderState;)V",
            "setupAnim(Lnet/minecraft/client/renderer/entity/state/WitchRenderState;)V"}, at = @At("TAIL"))
    private void limbbylimb$poseArms(@Coerce LivingEntityRenderState state, CallbackInfo ci) {
        MobLimbs limbs = MobLimbs.of(state);
        if (limbs.isCrawling()) {
            limbbylimb$arms.crawl(limbbylimb$head, state.walkAnimationPos);
            return;
        }
        limbbylimb$arms.hang(limbbylimb$rightLeg, limbbylimb$leftLeg);
        if (limbs.isDrinking()) limbbylimb$arms.drink(limbs.isPresent(Limb.RIGHT_ARM));
    }
    *///?} else {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", at = @At("TAIL"))
    private void limbbylimb$poseArms(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float headYaw, float headPitch,
                                     CallbackInfo ci) {
        MobLimbs limbs = MobLimbs.of(entity);
        if (limbs != null && limbs.isCrawling()) {
            limbbylimb$arms.crawl(limbbylimb$head, limbSwing);
            return;
        }
        limbbylimb$arms.hang(limbbylimb$rightLeg, limbbylimb$leftLeg);
        if (limbs != null && limbs.isDrinking()) limbbylimb$arms.drink(limbs.isPresent(Limb.RIGHT_ARM));
    }
    //?}

    @Override
    public SeparateArms limbbylimb$separateArms() {
        return limbbylimb$arms;
    }

    @Override
    public void limbbylimb$setSeparateArms(SeparateArms arms) {
        limbbylimb$arms = arms;
    }
}
