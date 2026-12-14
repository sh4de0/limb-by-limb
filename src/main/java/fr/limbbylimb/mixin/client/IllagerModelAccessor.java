package fr.limbbylimb.mixin.client;

import net.minecraft.client.model.IllagerModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Client side, every loader: an illager's limbs, private to its model (see {@code client.mob.mcX.MobParts}). */
@Mixin(IllagerModel.class)
public interface IllagerModelAccessor {

    @Accessor("arms")
    ModelPart limbbylimb$crossedArms();

    @Accessor("rightArm")
    ModelPart limbbylimb$rightArm();

    @Accessor("leftArm")
    ModelPart limbbylimb$leftArm();

    @Accessor("rightLeg")
    ModelPart limbbylimb$rightLeg();

    @Accessor("leftLeg")
    ModelPart limbbylimb$leftLeg();
}
