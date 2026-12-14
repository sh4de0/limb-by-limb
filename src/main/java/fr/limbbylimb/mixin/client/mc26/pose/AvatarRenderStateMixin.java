package fr.limbbylimb.mixin.client.mc26.pose;

import fr.limbbylimb.client.pose.mc26.LimbPose;
import fr.limbbylimb.client.grab.mc26.GrabPose;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Client side, every loader (26.x): a player's render state carries its limbs' pose for the frame ({@link LimbPose}) and the grab it is in ({@link GrabPose}). */
@Mixin(AvatarRenderState.class)
public abstract class AvatarRenderStateMixin implements LimbPose.Holder, GrabPose.Holder {

    @Unique
    private final LimbPose limbbylimb$limbPose = new LimbPose();

    @Unique
    private final GrabPose limbbylimb$grabPose = new GrabPose();

    @Override
    public LimbPose limbbylimb$limbPose() {
        return limbbylimb$limbPose;
    }

    @Override
    public GrabPose limbbylimb$grabPose() {
        return limbbylimb$grabPose;
    }
}
