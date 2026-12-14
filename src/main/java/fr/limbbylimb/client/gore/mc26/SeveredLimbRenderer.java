package fr.limbbylimb.client.gore.mc26;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.limbbylimb.client.ClientConfig;
import fr.limbbylimb.client.gore.BodyLooks;
import fr.limbbylimb.client.gore.HeadRenderer;
import fr.limbbylimb.client.gore.SeveredLimbDrawing;
import fr.limbbylimb.client.render.mc26.SubmitTarget;
import fr.limbbylimb.limb.SeveredLimb;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Draws a {@link SeveredLimb} (26.x), but a head with a spine ({@link HeadRenderer} does, with it): its
 * state taken once per frame, drawn by {@link SeveredLimbDrawing}, with the entity's shadow.
 */
public final class SeveredLimbRenderer extends EntityRenderer<SeveredLimb, SeveredLimbRenderState> {

    private static final float SHADOW_RADIUS = 0.25F;
    /**
     * Limbs lying on the ground all rest at the same height: two lying across each other would have their
     * faces in the same planes and flicker (z-fighting), as would the face they lie on with the ground.
     * Each is drawn a little above it, by a step of its own (from its entity id): at most 0.14 pixel.
     */
    private static final float LIFT = 0.001F;
    private static final float LIFT_STEP = 0.001F;
    private static final int LIFT_STEPS = 8;

    public SeveredLimbRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = SHADOW_RADIUS;
    }

    @Override
    public SeveredLimbRenderState createRenderState() {
        return new SeveredLimbRenderState();
    }

    @Override
    public void extractRenderState(SeveredLimb severed, SeveredLimbRenderState state, float partialTick) {
        super.extractRenderState(severed, state, partialTick);
        Vec3 offset = severed.drawnOffset(partialTick);
        state.x += offset.x;
        state.y += offset.y;
        state.z += offset.z;
        UUID owner = severed.owner();
        BodyLooks.Look look = BodyLooks.of(owner);
        state.limb = severed.limb();
        state.texture = look.texture();
        state.shape = look.shape();
        state.seed = owner.hashCode();
        state.gore = ClientConfig.gore() && severed.bodyKind().bleeds();
        state.headHere = !severed.bodyKind().isAlive();
        state.scale = severed.scale();
        severed.orientation(partialTick, state.orientation);
        state.sink = severed.sink(partialTick);
        state.lift = LIFT + Math.floorMod(severed.getId(), LIFT_STEPS) * LIFT_STEP;
    }

    @Override
    public void submit(SeveredLimbRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        // A head with a spine is drawn with it, from where it came out of the hand (HeadRenderer): here only its shadow.
        if (!state.limb.isHead() || state.headHere) {
            SeveredLimbDrawing.draw(state.limb, state.shape, state.texture, state.seed, state.gore, state.scale, state.orientation, state.lift,
                    state.sink, state.lightCoords, poseStack, new SubmitTarget(collector));
        }
        super.submit(state, poseStack, collector, camera);
    }
}
