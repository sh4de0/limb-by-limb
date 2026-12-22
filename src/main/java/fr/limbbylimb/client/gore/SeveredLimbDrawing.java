package fr.limbbylimb.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.limbbylimb.client.ClientConfig;
import fr.limbbylimb.client.render.DrawTarget;
import fr.limbbylimb.client.render.Poses;
import fr.limbbylimb.limb.Limb;
import fr.limbbylimb.limb.SeveredLimb;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionfc;
import org.joml.Vector3fc;

/**
 * Draws a {@link SeveredLimb} (a head too, when it has no spine to be drawn with by {@link HeadRenderer}):
 * the limb from its torn end ({@link TornMesh.Part#SEVERED}) to the hand or foot, in its owner's skin or
 * texture and shape ({@link BodyLooks}), outer layer included, as big as its body, turned as the entity
 * says and sunk into the ground at the end of its time. Called by each generation's
 * {@code SeveredLimbRenderer}, at the entity's place.
 */
public final class SeveredLimbDrawing {

    /** The entity's shadow (blocks). */
    public static final float SHADOW_RADIUS = 0.25F;
    /** A hat layer's thickness over the head (model pixels). */
    private static final float HAT_THICKNESS = 0.5F;
    /**
     * Limbs lying on the ground all rest at the same height: two lying across each other would have their
     * faces in the same planes and flicker (z-fighting), as would the face they lie on with the ground.
     * Each is drawn a little above it, by a step of its own (from its entity id): at most 0.14 pixel.
     */
    private static final float LIFT = 0.001F;
    private static final float LIFT_STEP = 0.001F;
    private static final int LIFT_STEPS = 8;

    private SeveredLimbDrawing() {}

    /**
     * Draws {@code limb} of a body shaped {@code shape} in {@code texture}, its stump's variant {@code seed},
     * {@code scale} times a player's size, turned by {@code orientation}, {@code lift} above where it lies
     * and {@code sink} into it (blocks).
     */
    public static void draw(Limb limb, BodyShape shape, ResourceLocation texture, int seed, boolean gore, float scale, Quaternionfc orientation,
                            float lift, float sink, int light, PoseStack poseStack, DrawTarget target) {
        TornMesh mesh = TornMesh.of(limb, shape, seed, TornMesh.Part.SEVERED, gore);
        poseStack.pushPose();
        poseStack.translate(0.0F, halfThickness(limb, shape) * scale + lift - sink, 0.0F);
        Poses.rotate(poseStack, orientation);
        // Model space, as the living entity renderer turns it: x and y flipped, the player's scale (times the body's).
        float modelScale = Limb.PIXEL * 16.0F * scale;
        poseStack.scale(-modelScale, -modelScale, modelScale);
        Vector3fc center = mesh.center();
        poseStack.translate(-center.x() / 16.0F, -center.y() / 16.0F, -center.z() / 16.0F);
        int overlay = OverlayTexture.NO_OVERLAY;
        GoreQuads.draw(target, poseStack, RenderType.entityTranslucent(texture), mesh.quads(TornMesh.Layer.SKIN), light, overlay);
        GoreQuads.draw(target, poseStack, RenderType.entityTranslucent(texture), mesh.quads(TornMesh.Layer.SLEEVE), light, overlay);
        if (gore) GoreQuads.draw(target, poseStack, RenderType.entityCutoutNoCull(GoreMaterial.TEXTURE), mesh.quads(TornMesh.Layer.GORE), light, overlay);
        poseStack.popPose();
    }

    /** How far the severed limb with entity id {@code entityId} is drawn above where it lies (blocks), its own among the limbs lying with it. */
    public static float lift(int entityId) {
        return LIFT + Math.floorMod(entityId, LIFT_STEPS) * LIFT_STEP;
    }

    /** The middle of the piece {@code severed} is (its limb's own space, model pixels): what is drawn at its place. */
    public static Vector3fc center(SeveredLimb severed) {
        return TornMesh.of(severed.limb(), BodyLooks.of(severed.owner()).shape(), severed.owner().hashCode(), TornMesh.Part.SEVERED,
                ClientConfig.gore() && severed.bodyKind().bleeds()).center();
    }

    /** How high above {@code severed}'s place its middle is drawn (blocks). */
    public static double centerHeight(SeveredLimb severed) {
        return halfThickness(severed.limb(), BodyLooks.of(severed.owner()).shape()) * severed.scale() + lift(severed.getId()) - severed.sink(1.0F);
    }

    /**
     * How high above the ground the middle of the piece is once it lies on a side (blocks, at a player's
     * size): half its box across, the head's with its hat ({@link SeveredLimb#halfThickness} for a player's).
     */
    private static float halfThickness(Limb limb, BodyShape shape) {
        if (limb.isHead()) {
            SkinMap head = shape.head();
            return (Math.max(head.maxX() - head.minX(), head.maxZ() - head.minZ()) / 2.0F + HAT_THICKNESS) * Limb.PIXEL;
        }
        BodyShape.LimbBox box = shape.limb(limb);
        return Math.max(box.x1() - box.x0(), box.z1() - box.z0()) / 2.0F * Limb.PIXEL;
    }
}
