package fr.limbbylimb.mixin.client.mc26.pose;

import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;
import java.util.Map;

/** Client side, every loader (26.x): the boxes and children of a model part, for drawing a limb bent (see {@code pose.mc26.BentLimbs}). */
@Mixin(ModelPart.class)
public interface ModelPartAccessor {

    @Accessor("cubes")
    List<ModelPart.Cube> limbbylimb$cubes();

    @Accessor("children")
    Map<String, ModelPart> limbbylimb$children();
}
