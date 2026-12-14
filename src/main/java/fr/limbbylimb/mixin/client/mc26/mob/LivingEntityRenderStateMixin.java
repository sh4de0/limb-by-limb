package fr.limbbylimb.mixin.client.mc26.mob;

import fr.limbbylimb.client.grab.mc26.GrabPose;
import fr.limbbylimb.client.mob.mc26.MobLimbs;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Client side, every loader (26.x): a living entity's render state carries the grab it is in
 * ({@link GrabPose}, a player's or a mob's) and, for a mob, its limbs for the frame ({@link MobLimbs}).
 */
@Mixin(LivingEntityRenderState.class)
public abstract class LivingEntityRenderStateMixin implements GrabPose.Holder, MobLimbs.Holder {

    @Unique
    private final GrabPose limbbylimb$grabPose = new GrabPose();

    @Unique
    private final MobLimbs limbbylimb$mobLimbs = new MobLimbs();

    @Override
    public GrabPose limbbylimb$grabPose() {
        return limbbylimb$grabPose;
    }

    @Override
    public MobLimbs limbbylimb$mobLimbs() {
        return limbbylimb$mobLimbs;
    }
}
