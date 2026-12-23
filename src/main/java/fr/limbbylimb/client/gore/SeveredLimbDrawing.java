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
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Draws a {@link SeveredLimb} (a head too, when it has no spine to be drawn with by {@link HeadRenderer}):
 * the limb from its torn end ({@link TornMesh.Part#SEVERED}) to the hand or foot, in its owner's skin or
 * texture and shape ({@link BodyLooks}), outer layer included, as big as its body, turned as the entity
 * says, limp at its elbow or knee, what hangs from it trailing ({@link StrandRenderer}), its colours gone
 * and sunk into the ground at the end of its time. Called by each generation's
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
     * A severed limb as it is drawn this frame: {@code limb} of a body shaped {@code shape} in {@code texture},
     * its stump's variant {@code seed}, {@code scale} times a player's size, turned by {@code orientation}, its
     * middle {@code height} above the entity's place (blocks); its joint's {@code bend} (radians), the way it
     * goes ({@code drift}, blocks per tick), the time (ticks) and how far {@code gone} it is (0 to 1).
     */
    public record Piece(Limb limb, BodyShape shape, ResourceLocation texture, int seed, boolean gore, float scale, Quaternionfc orientation,
                        float height, float ground, float bend, Vec3 drift, float time, float gone) {}

    /** {@code severed} at {@code partialTick}, or null for a head with a spine (drawn with it by {@link HeadRenderer}). */
    @Nullable
    public static Piece piece(SeveredLimb severed, float partialTick) {
        Limb limb = severed.limb();
        if (limb.isHead() && severed.bodyKind().isAlive()) return null;
        BodyLooks.Look look = BodyLooks.of(severed.owner());
        // An elbow gives forwards, a knee backwards.
        float bend = severed.bend(partialTick) * (limb.isArm() ? -1.0F : 1.0F);
        float lying = lift(severed.getId()) - severed.sink(partialTick);
        return new Piece(limb, look.shape(), look.texture(), severed.owner().hashCode(), ClientConfig.gore() && severed.bodyKind().bleeds(), severed.scale(),
                severed.orientation(partialTick, new Quaternionf()), middleHeight(severed, look.shape(), partialTick) + lying,
                severed.onGround() ? lying : Float.NaN, bend, severed.drift(partialTick), severed.tickCount + partialTick, severed.decay(partialTick));
    }

    /** How high above its place the middle of {@code severed} is (blocks), as its body's {@code shape} makes it. */
    static float middleHeight(SeveredLimb severed, BodyShape shape, float partialTick) {
        return severed.middleHeight(partialTick, halfSize(severed.limb(), shape).mul(Limb.PIXEL * severed.scale()));
    }

    /** Draws {@code piece} at its entity's place. */
    public static void draw(Piece piece, int light, PoseStack poseStack, DrawTarget target) {
        TornMesh mesh = TornMesh.of(piece.limb(), piece.shape(), piece.seed(), TornMesh.Part.SEVERED, piece.gore());
        poseStack.pushPose();
        poseStack.translate(0.0F, piece.height(), 0.0F);
        Poses.rotate(poseStack, piece.orientation());
        // Model space, as the living entity renderer turns it: x and y flipped, the player's scale (times the body's).
        float modelScale = Limb.PIXEL * 16.0F * piece.scale();
        poseStack.scale(-modelScale, -modelScale, modelScale);
        Vector3fc center = mesh.center();
        poseStack.translate(-center.x() / 16.0F, -center.y() / 16.0F, -center.z() / 16.0F);
        mesh = mesh.seenFrom(poseStack.last().pose());
        int overlay = OverlayTexture.NO_OVERLAY;
        int tint = decayed(piece.gone());
        GoreQuads.Bend bend = piece.limb().isHead() ? GoreQuads.Bend.NONE : GoreQuads.Bend.at(mesh.jointY(), piece.bend(), piece.shape().limb(piece.limb()));
        RenderType body = RenderType.entityTranslucent(piece.texture());
        GoreQuads.drawClosed(target, poseStack, body, mesh.quads(TornMesh.Layer.SKIN), bend, tint, light, overlay);
        GoreQuads.draw(target, poseStack, body, mesh.quads(TornMesh.Layer.SLEEVE), bend, tint, light, overlay);
        GoreQuads.drawClosed(target, poseStack, RenderType.entityCutoutNoCull(GoreMaterial.TEXTURE), mesh.quads(TornMesh.Layer.BREAK), GoreQuads.Bend.NONE, tint, light, overlay);
        if (piece.gore()) {
            GoreQuads.drawClosed(target, poseStack, RenderType.entityCutoutNoCull(GoreMaterial.TEXTURE), mesh.quads(TornMesh.Layer.GORE), GoreQuads.Bend.NONE, tint, light, overlay);
            StrandRenderer.draw(target, poseStack, mesh.strands(), sway(piece, center), tint, light, overlay);
        }
        poseStack.popPose();
    }

    /** What pulls on the strands of {@code piece}, in its own space: the world's down, its flight, the ground it lies on. */
    private static StrandRenderer.Sway sway(Piece piece, Vector3fc center) {
        Quaternionf toPiece = new Quaternionf(piece.orientation()).conjugate();
        Vector3f down = toPiece.transform(new Vector3f(0.0F, -1.0F, 0.0F)).mul(-1.0F, -1.0F, 1.0F);
        Vec3 drift = piece.drift().scale(-GoreTuning.STRAND_DRAG);
        Vector3f drag = toPiece.transform(new Vector3f((float) drift.x, (float) drift.y, (float) drift.z)).mul(-1.0F, -1.0F, 1.0F);
        float ground = Float.isNaN(piece.ground()) ? Float.NaN
                : down.dot(center) + (piece.height() - piece.ground()) / (Limb.PIXEL * piece.scale());
        return new StrandRenderer.Sway(down, drag, piece.time(), ground);
    }

    /** What the colours of a piece {@code gone} that far are multiplied by. */
    private static int decayed(float gone) {
        if (gone <= 0.0F) return GoreQuads.UNTINTED;
        int red = Math.round(255.0F * Mth.lerp(gone, 1.0F, 0.62F));
        int green = Math.round(255.0F * Mth.lerp(gone, 1.0F, 0.55F));
        int blue = Math.round(255.0F * Mth.lerp(gone, 1.0F, 0.50F));
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }

    /** How far the severed limb with entity id {@code entityId} is drawn above where it lies (blocks), its own among the limbs lying with it. */
    private static float lift(int entityId) {
        return LIFT + Math.floorMod(entityId, LIFT_STEPS) * LIFT_STEP;
    }

    /** The middle of the piece {@code severed} is (its limb's own space, model pixels): what is drawn at its place. */
    public static Vector3fc center(SeveredLimb severed) {
        return TornMesh.of(severed.limb(), BodyLooks.of(severed.owner()).shape(), severed.owner().hashCode(), TornMesh.Part.SEVERED,
                ClientConfig.gore() && severed.bodyKind().bleeds()).center();
    }

    /** {@code severed}, just thrown, goes on from where the client drew the limb last: its middle at {@code middle}, turned by {@code turn}. */
    public static void goOnFrom(SeveredLimb severed, Vec3 middle, Quaternionfc turn) {
        severed.goOnFrom(middle.subtract(0.0, lift(severed.getId()) - severed.sink(1.0F), 0.0), turn,
                halfSize(severed.limb(), BodyLooks.of(severed.owner()).shape()).mul(Limb.PIXEL * severed.scale()));
    }

    /** Half the piece's box (model pixels), the head's with its hat. */
    private static Vector3f halfSize(Limb limb, BodyShape shape) {
        if (limb.isHead()) {
            SkinMap head = shape.head();
            return new Vector3f((Math.max(head.maxX() - head.minX(), head.maxZ() - head.minZ()) / 2.0F + HAT_THICKNESS));
        }
        BodyShape.LimbBox box = shape.limb(limb);
        return new Vector3f((box.x1() - box.x0()) / 2.0F, (box.bottom() - box.tearY(limb)) / 2.0F, (box.z1() - box.z0()) / 2.0F);
    }
}
