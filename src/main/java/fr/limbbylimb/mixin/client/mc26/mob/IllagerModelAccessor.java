package fr.limbbylimb.mixin.client.mc26.mob;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.monster.illager.IllagerModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Client side, every loader (26.x): an illager's limbs, private to its model (see {@code client.mob.mc26.MobParts}). */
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
