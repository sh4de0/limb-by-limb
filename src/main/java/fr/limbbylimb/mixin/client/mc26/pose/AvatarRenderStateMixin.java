package fr.limbbylimb.mixin.client.mc26.pose;

import fr.limbbylimb.client.pose.LimbPose;
import fr.limbbylimb.client.pose.mc26.LimbPoses;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Client side, every loader (26.x): a player's render state carries its limbs' pose for the frame ({@link LimbPose}). */
@Mixin(AvatarRenderState.class)
public abstract class AvatarRenderStateMixin implements LimbPoses.Holder {

    @Unique
    private final LimbPose limbbylimb$limbPose = new LimbPose();

    @Override
    public LimbPose limbbylimb$limbPose() {
        return limbbylimb$limbPose;
    }
}
