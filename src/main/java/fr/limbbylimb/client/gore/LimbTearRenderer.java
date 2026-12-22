package fr.limbbylimb.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.limbbylimb.client.gore.TissueStrands.Strand;
import fr.limbbylimb.client.grab.LimbTear;
import fr.limbbylimb.client.render.DrawTarget;
import fr.limbbylimb.client.render.Poses;
import fr.limbbylimb.client.render.Vertices;
import fr.limbbylimb.limb.BodyKind;
import fr.limbbylimb.limb.Limb;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * A limb half torn off ({@link LimbTear}), from the moment its joint opens: in place of the model's limb,
 * the two pieces it will be once it is gone, the stump and the severed limb ({@link TornMesh}: so nothing
 * changes at the snap but that they are apart), the limb's piece pulled out of the other; and what still
 * joins them: the cloth, which rips first, then the skin ({@link SkinStrips}), strands of flesh, and
 * tendons, the last to go ({@link TissueStrands}). A bone or a stick only cracks: splinters across the
 * crack. Once the limb is gone, the shreds left on the stump (which {@link StumpRenderer} draws) spring
 * back. Drawn with the body's stumps, by each generation's {@code Stumps}.
 */
public final class LimbTearRenderer {

    /** When the cloth and the skin split around the limb, as shares of the opening. */
    private static final float CLOTH_FROM = 0.02F;
    private static final float CLOTH_TO = 0.2F;
    private static final float SKIN_FROM = 0.12F;
    private static final float SKIN_TO = 0.7F;
    /** The strands: how many, how thick (pixels), and when they snap (shares of the opening). */
    private static final int FLESH_STRANDS = 6;
    private static final float FLESH_MIN = 0.7F;
    private static final float FLESH_MAX = 1.3F;
    private static final float FLESH_SNAPS_FROM = 0.4F;
    private static final float FLESH_SNAPS_TO = 0.78F;
    private static final int TENDONS = 7;
    private static final float TENDON_MIN = 0.34F;
    private static final float TENDON_MAX = 0.6F;
    private static final float TENDON_SNAPS_FROM = 0.62F;
    private static final float TENDON_SNAPS_TO = 0.98F;
    private static final int SPLINTERS = 5;
    private static final float SPLINTER = 0.45F;
    private static final float SPLINTER_SNAPS_FROM = 0.3F;
    /** Snaps with the limb only. */
    private static final float LAST = 2.0F;
    /** The strands take hold this deep in each piece (pixels). */
    private static final float ROOT_DEPTH = 0.9F;
    private static final float PLAIN_SHADE = 0.55F;
    /** What sticks out of the wounds (lumps of flesh) stays under the skin until the joint is this open. */
    private static final float TUCKED_IN = 0.06F;
    private static final float STICKS_OUT = 1.8F;
    private static final float OUT_FROM = 0.3F;
    private static final float OUT_TO = 0.85F;
    /** The sides a stump leaves out, seen while it is pulled out sideways: just under the skin. */
    private static final float LINING = 0.04F;

    private LimbTearRenderer() {}

    /**
     * Draws the limb of {@code tear} on {@code body}, posed ({@code present}: still on; else only what is left on
     * its stump), its pose blended by {@code weight} with the body's own motion.
     */
    public static void draw(StumpRenderer.Body body, LimbTear tear, boolean present, float weight, PoseStack poseStack, DrawTarget target) {
        if (!tear.isOpen()) return;
        Limb limb = tear.limb();
        ModelPart part = body.parts().apply(limb);
        BodyShape.LimbBox box = body.shape().limb(limb);
        Vector3f offset = new Vector3f(tear.offset()).mul(weight);
        Quaternionf pieceTurn = new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot);
        Quaternionf stumpTurn = present ? new Quaternionf(pieceTurn).mul(tear.stumpInPiece()) : stumpTurn(body, limb, part);
        float stretch = present ? tear.stretch() : 1.0F;
        Matrix4f stump = new Matrix4f().rotate(stumpTurn).scale(1.0F, stretch, 1.0F);
        Matrix4f piece = new Matrix4f().translate(offset).rotate(pieceTurn).scale(1.0F, stretch, 1.0F);

        poseStack.pushPose();
        if (body.root() != null) body.root().translateAndRotate(poseStack);
        // The model's part hangs where the limb's piece is: back to where the limb was.
        float scale = body.scale();
        Vector3f from = present ? new Vector3f(offset).mul(scale) : new Vector3f();
        poseStack.translate((part.x - from.x) / 16.0F, (part.y - from.y) / 16.0F, (part.z - from.z) / 16.0F);
        if (scale != 1.0F) poseStack.scale(scale, scale, scale);

        boolean outer = body.showsOuterLayer().test(limb) && box.outer() != null;
        if (present) {
            piece(body, TornMesh.of(limb, body.shape(), body.seed(), TornMesh.Part.STUMP, body.gore()), box, outer, tear, stumpTurn, new Vector3f(),
                    stretch, poseStack, target);
            piece(body, TornMesh.of(limb, body.shape(), body.seed(), TornMesh.Part.SEVERED, body.gore()), box, outer, tear, pieceTurn, offset,
                    stretch, poseStack, target);
        }

        List<TornMesh.Quad> skin = new ArrayList<>();
        List<TornMesh.Quad> gore = new ArrayList<>();
        lining(skin, limb, box, stump);
        boolean flesh = tear.kind() == BodyKind.FLESH;
        int seed = body.seed() * 31 + limb.ordinal();
        float tearY = box.tearY(limb);
        Direction against = limb.isArm() ? limb.isRight() ? Direction.EAST : Direction.WEST : null;
        if (present && flesh) {
            new SkinStrips(skin, box.skin(), tearY, stump, piece, tear.gap(), body.gore(), against).add(SKIN_FROM, SKIN_TO, seed, tear::brokenFor);
            if (outer) new SkinStrips(skin, box.outer(), tearY, stump, piece, tear.gap(), false, against).add(CLOTH_FROM, CLOTH_TO, seed + 7, tear::brokenFor);
        }
        List<Strand> strands = flesh ? tissue(box, tearY, seed) : splinters(box, tearY, seed);
        TissueStrands.add(body.gore() ? gore : skin, strands, stump, piece, tear.maxGap(), tear::brokenFor, tear.remains(), present,
                body.gore() ? null : plain(box, tearY, flesh));
        GoreQuads.draw(target, poseStack, RenderType.entityTranslucent(body.texture()), skin, body.light(), body.overlay());
        GoreQuads.draw(target, poseStack, RenderType.entityCutoutNoCull(GoreMaterial.TEXTURE), gore, body.light(), body.overlay());
        poseStack.popPose();
    }

    /** What is left of {@code limb}'s turn, as {@link StumpRenderer} draws its stump. */
    private static Quaternionf stumpTurn(StumpRenderer.Body body, Limb limb, ModelPart part) {
        float swing = GoreTuning.STUMP_SWING;
        ModelPart torso = limb.isArm() ? body.torso() : null;
        return new Quaternionf().rotationZYX((torso != null ? torso.zRot : 0.0F) + swing * part.zRot,
                (torso != null ? torso.yRot : 0.0F) + swing * part.yRot, (torso != null ? torso.xRot : 0.0F) + swing * part.xRot);
    }

    /** One of the two pieces, as it is drawn on its own, but for what sticks out of its wound, tucked in at first. */
    private static void piece(StumpRenderer.Body body, TornMesh mesh, BodyShape.LimbBox box, boolean outer, LimbTear tear, Quaternionf turn,
                              Vector3f offset, float stretch, PoseStack poseStack, DrawTarget target) {
        poseStack.pushPose();
        poseStack.translate(offset.x / 16.0F, offset.y / 16.0F, offset.z / 16.0F);
        Poses.rotate(poseStack, turn);
        if (stretch != 1.0F) poseStack.scale(1.0F, stretch, 1.0F);
        RenderType texture = RenderType.entityTranslucent(body.texture());
        GoreQuads.draw(target, poseStack, texture, mesh.quads(TornMesh.Layer.SKIN), body.light(), body.overlay());
        if (outer) GoreQuads.draw(target, poseStack, texture, mesh.quads(TornMesh.Layer.SLEEVE), body.light(), body.overlay());
        if (body.gore()) {
            tuckedIn(body, mesh.quads(TornMesh.Layer.GORE), box, sticksOut(tear.opening()), poseStack, target);
        }
        poseStack.popPose();
    }

    /** How far what sticks out of a wound shows past the skin (model pixels) once it is open by {@code opening} (0 to 1). */
    static float sticksOut(float opening) {
        return Mth.lerp(GoreFaces.smooth((opening - OUT_FROM) / (OUT_TO - OUT_FROM)), -TUCKED_IN, STICKS_OUT);
    }

    /** {@code quads} kept within {@code box}'s sides, but for {@code out} (model pixels). */
    static void tuckedIn(StumpRenderer.Body body, List<TornMesh.Quad> quads, BodyShape.LimbBox box, float out, PoseStack poseStack,
                                 DrawTarget target) {
        int light = body.light();
        int overlay = body.overlay();
        target.draw(poseStack, RenderType.entityCutoutNoCull(GoreMaterial.TEXTURE), (pose, buffer) -> {
            Matrix4f matrix = pose.pose();
            Vector3f position = new Vector3f();
            Vector3f normal = new Vector3f();
            for (TornMesh.Quad quad : quads) {
                Vertices.normal(pose, quad.normal(), normal);
                for (float[] corner : quad.corners()) {
                    float x = Mth.clamp(corner[0], box.x0() - out, box.x1() + out);
                    float z = Mth.clamp(corner[2], box.z0() - out, box.z1() + out);
                    matrix.transformPosition(x / 16.0F, corner[1] / 16.0F, z / 16.0F, position);
                    Vertices.put(buffer, position.x, position.y, position.z, quad.color(), corner[3], corner[4], overlay, light, normal.x, normal.y, normal.z);
                }
            }
        });
    }

    /**
     * The sides a stump has not: an arm's against the torso, the top of a leg's. Pulled out sideways, what
     * is left on the body shows them.
     */
    private static void lining(List<TornMesh.Quad> into, Limb limb, BodyShape.LimbBox box, Matrix4f stump) {
        Direction side = !limb.isArm() ? Direction.DOWN : limb.isRight() ? Direction.EAST : Direction.WEST;
        float bottom = limb.isArm() ? box.tearY(limb) - GoreTuning.SKIN_JAG : box.top();
        float[][] corners = GoreFaces.corners(side, box.x0() + LINING, box.x1() - LINING, box.top() + LINING, bottom, box.z0() + LINING, box.z1() - LINING);
        GoreFaces.skinUv(corners, box.skin(), side, Float.NaN);
        Vector3f at = new Vector3f();
        for (float[] corner : corners) {
            stump.transformPosition(corner[0], corner[1], corner[2], at);
            corner[0] = at.x;
            corner[1] = at.y;
            corner[2] = at.z;
        }
        Vector3f normal = stump.transformDirection(side.getStepX(), side.getStepY(), side.getStepZ(), new Vector3f()).normalize();
        into.add(new TornMesh.Quad(corners, normal, GoreFaces.grey(1.0F)));
    }

    /** The strands of a joint of flesh: thick ones of muscle, thin tendons that hold longer, the last until the limb goes. */
    private static List<Strand> tissue(BodyShape.LimbBox box, float tearY, int seed) {
        RandomSource random = RandomSource.create(seed);
        List<Strand> strands = new ArrayList<>(FLESH_STRANDS + TENDONS);
        for (int i = 0; i < FLESH_STRANDS; i++) {
            float at = (i + random.nextFloat()) / FLESH_STRANDS;
            strands.add(strand(box, tearY, random, Mth.lerp(random.nextFloat(), FLESH_MIN, FLESH_MAX), Mth.lerp(random.nextFloat(), 2.0F, 3.0F),
                    Mth.lerp(at, FLESH_SNAPS_FROM, FLESH_SNAPS_TO), random.nextFloat() < 0.6F ? GoreMaterial.FLESH : GoreMaterial.FLESH_DARK));
        }
        for (int i = 0; i < TENDONS; i++) {
            float snapsAt = i == TENDONS - 1 ? LAST : Mth.lerp((i + random.nextFloat()) / (TENDONS - 1), TENDON_SNAPS_FROM, TENDON_SNAPS_TO);
            strands.add(strand(box, tearY, random, Mth.lerp(random.nextFloat(), TENDON_MIN, TENDON_MAX), Mth.lerp(random.nextFloat(), 2.4F, 4.2F),
                    snapsAt, GoreMaterial.SINEW));
        }
        return strands;
    }

    /** The splinters across a crack: short, straight. */
    private static List<Strand> splinters(BodyShape.LimbBox box, float tearY, int seed) {
        RandomSource random = RandomSource.create(seed);
        List<Strand> strands = new ArrayList<>(SPLINTERS);
        for (int i = 0; i < SPLINTERS; i++) {
            float snapsAt = i == SPLINTERS - 1 ? LAST : Mth.lerp((i + random.nextFloat()) / (SPLINTERS - 1), SPLINTER_SNAPS_FROM, 1.0F);
            strands.add(strand(box, tearY, random, SPLINTER, 0.0F, snapsAt, GoreMaterial.BONE));
        }
        return strands;
    }

    /** A strand from somewhere in the limb's section to about the same place across the tear, most of them near its sides, where they show. */
    private static Strand strand(BodyShape.LimbBox box, float tearY, RandomSource random, float width, float slack, float snapsAt, GoreMaterial material) {
        float halfX = Math.max(0.0F, (box.x1() - box.x0() - width) / 2.0F - 0.15F);
        float halfZ = Math.max(0.0F, (box.z1() - box.z0() - width) / 2.0F - 0.15F);
        float angle = random.nextFloat() * Mth.TWO_PI;
        float out = 0.35F + 0.65F * Mth.sqrt(random.nextFloat());
        // Out to the sides of the box, not of a circle in it.
        float square = out / Math.max(Math.abs(Mth.cos(angle)), Math.abs(Mth.sin(angle)));
        float x = (box.x0() + box.x1()) / 2.0F + halfX * square * Mth.cos(angle);
        float z = (box.z0() + box.z1()) / 2.0F + halfZ * square * Mth.sin(angle);
        float acrossX = Mth.clamp(x + (random.nextFloat() - 0.5F) * 1.4F, box.x0() + width / 2.0F, box.x1() - width / 2.0F);
        float acrossZ = Mth.clamp(z + (random.nextFloat() - 0.5F) * 1.4F, box.z0() + width / 2.0F, box.z1() - width / 2.0F);
        return new Strand(new Vector3f(x, tearY - ROOT_DEPTH, z), new Vector3f(acrossX, tearY + ROOT_DEPTH, acrossZ), width, slack, snapsAt,
                0.3F + 0.4F * random.nextFloat(), random.nextFloat(), material);
    }

    /** Without gore, and for bone and wood, the strands are in the limb's own colours at the tear, darker inside flesh. */
    @Nullable
    private static TissueStrands.Paint plain(BodyShape.LimbBox box, float tearY, boolean flesh) {
        SkinMap skin = box.skin();
        float x = (box.x0() + box.x1()) / 2.0F;
        float[] from = skin.uv(Direction.NORTH, x, tearY, box.z0());
        float[] to = skin.uv(Direction.NORTH, Math.min(box.x1(), x + 1.0F), tearY + 2.0F, box.z0());
        return new TissueStrands.Paint(from[0] / skin.textureWidth(), from[1] / skin.textureHeight(), to[0] / skin.textureWidth(),
                to[1] / skin.textureHeight(), GoreFaces.grey(flesh ? PLAIN_SHADE : 1.0F));
    }
}
