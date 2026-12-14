package fr.limbbylimb.client.gore.mc26;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.limbbylimb.client.ClientConfig;
import fr.limbbylimb.client.gore.BodyShape;
import fr.limbbylimb.client.gore.GoreMaterial;
import fr.limbbylimb.client.gore.SkinMap;
import fr.limbbylimb.client.gore.TornMesh;
import fr.limbbylimb.limb.Limb;
import fr.limbbylimb.limb.SeveredLimb;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

import java.util.UUID;

/**
 * Draws a {@link SeveredLimb} (26.x), but a head with a spine ({@link HeadRenderer} does, with it): the limb
 * from its torn end ({@link TornMesh.Part#SEVERED}) to the hand or foot, in its owner's skin or texture and
 * shape ({@link BodyLooks}), outer layer included, as big as its body, turned as the entity says and sunk
 * into the ground at the end of its time.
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
    /** A hat layer's thickness over the head (model pixels). */
    private static final float HAT_THICKNESS = 0.5F;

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
        if (state.limb.isHead() && !state.headHere) {
            super.submit(state, poseStack, collector, camera);
            return;
        }
        TornMesh mesh = TornMesh.of(state.limb, state.shape, state.seed, TornMesh.Part.SEVERED, state.gore);
        poseStack.pushPose();
        poseStack.translate(0.0F, halfThickness(state) * state.scale + state.lift - state.sink, 0.0F);
        poseStack.rotate(state.orientation);
        // Model space, as the living entity renderer turns it: x and y flipped, the player's scale (times the body's).
        float scale = Limb.PIXEL * 16.0F * state.scale;
        poseStack.scale(-scale, -scale, scale);
        Vector3fc center = mesh.center();
        poseStack.translate(-center.x() / 16.0F, -center.y() / 16.0F, -center.z() / 16.0F);
        int overlay = OverlayTexture.NO_OVERLAY;
        GoreQuads.submit(collector, poseStack, RenderTypes.entityTranslucent(state.texture), mesh.quads(TornMesh.Layer.SKIN), state.lightCoords, overlay);
        GoreQuads.submit(collector, poseStack, RenderTypes.entityTranslucent(state.texture), mesh.quads(TornMesh.Layer.SLEEVE), state.lightCoords, overlay);
        if (state.gore) {
            GoreQuads.submit(collector, poseStack, RenderTypes.entityCutout(GoreMaterial.TEXTURE), mesh.quads(TornMesh.Layer.GORE), state.lightCoords, overlay);
        }
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    /**
     * How high above the ground the middle of the piece is once it lies on a side (blocks, at a player's
     * size): half its box across, the head's with its hat ({@link SeveredLimb#halfThickness} for a player's).
     */
    private static float halfThickness(SeveredLimbRenderState state) {
        if (state.limb.isHead()) {
            SkinMap head = state.shape.head();
            return (Math.max(head.maxX() - head.minX(), head.maxZ() - head.minZ()) / 2.0F + HAT_THICKNESS) * Limb.PIXEL;
        }
        BodyShape.LimbBox box = state.shape.limb(state.limb);
        return Math.max(box.x1() - box.x0(), box.z1() - box.z0()) / 2.0F * Limb.PIXEL;
    }
}
