package fr.limbbylimb.mixin.client.mc1.gore;

import net.minecraft.client.model.AgeableListModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Client side, every loader (1.x): how a young model draws its body (see {@code client.gore.mc1.Stumps}). */
@Mixin(AgeableListModel.class)
public interface AgeableListModelAccessor {

    @Accessor("scaleHead")
    boolean limbbylimb$scaleHead();

    @Accessor("babyHeadScale")
    float limbbylimb$babyHeadScale();

    @Accessor("babyBodyScale")
    float limbbylimb$babyBodyScale();

    @Accessor("bodyYOffset")
    float limbbylimb$bodyYOffset();
}
