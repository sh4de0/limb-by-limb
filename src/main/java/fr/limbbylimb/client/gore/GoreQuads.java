package fr.limbbylimb.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.limbbylimb.client.render.DrawTarget;
import fr.limbbylimb.client.render.Vertices;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/** Draws the quads of a {@link TornMesh}, in model pixels, as the pose stack places them. */
final class GoreQuads {

    /** No change to the quads' own colours. */
    static final int UNTINTED = -1;

    private static final float ON_JOINT = 1.0E-3F;

    /**
     * An elbow or a knee: what is below {@code jointY} turned by {@code angle} (radians, about x), the two
     * halves meeting on the plane halfway, as {@code client.pose.LimbJoint} bends a limb. The mesh has its
     * faces cut there.
     */
    record Bend(float jointY, float angle) {

        static final Bend NONE = new Bend(Float.NaN, 0.0F);

        boolean isBent() {
            return angle != 0.0F && !Float.isNaN(jointY);
        }
    }

    private GoreQuads() {}

    static void draw(DrawTarget target, PoseStack poseStack, RenderType renderType, List<TornMesh.Quad> quads, int light, int overlay) {
        draw(target, poseStack, renderType, quads, Bend.NONE, UNTINTED, light, overlay);
    }

    /** The same, bent, its colours multiplied by {@code tint} (ARGB). */
    static void draw(DrawTarget target, PoseStack poseStack, RenderType renderType, List<TornMesh.Quad> quads, Bend bend, int tint, int light, int overlay) {
        if (quads.isEmpty()) return;
        target.draw(poseStack, renderType, (pose, buffer) -> emit(quads, bend, tint, pose, buffer, light, overlay));
    }

    /** Emits {@code quads} into {@code buffer}, their colours multiplied by {@code tint} (ARGB). */
    static void emit(List<TornMesh.Quad> quads, PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int tint) {
        emit(quads, Bend.NONE, tint, pose, buffer, light, overlay);
    }

    private static void emit(List<TornMesh.Quad> quads, Bend bend, int tint, PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay) {
        Matrix4f matrix = pose.pose();
        Vector3f position = new Vector3f();
        Vector3f normal = new Vector3f();
        boolean bent = bend.isBent();
        Quaternionf turn = new Quaternionf().rotationX(bend.angle());
        float miter = (float) Math.tan(bend.angle() / 2.0F);
        for (TornMesh.Quad quad : quads) {
            normal.set(quad.normal());
            if (bent && isBelow(quad, bend.jointY())) turn.transform(normal);
            Vertices.normal(pose, normal, normal);
            int color = multiply(quad.color(), tint);
            for (float[] corner : quad.corners()) {
                position.set(corner[0], corner[1], corner[2]);
                if (bent) {
                    float past = corner[1] - bend.jointY();
                    if (past > ON_JOINT) turn.transform(position.sub(0.0F, bend.jointY(), 0.0F)).add(0.0F, bend.jointY(), 0.0F);
                    else if (past > -ON_JOINT) position.y -= corner[2] * miter;
                }
                matrix.transformPosition(position.div(16.0F));
                Vertices.put(buffer, position.x, position.y, position.z, color, corner[3], corner[4], overlay, light, normal.x, normal.y, normal.z);
            }
        }
    }

    private static boolean isBelow(TornMesh.Quad quad, float jointY) {
        for (float[] corner : quad.corners()) if (corner[1] > jointY + ON_JOINT) return true;
        return false;
    }

    /** {@code argb} multiplied by {@code tint} (ARGB), channel by channel. */
    static int multiply(int argb, int tint) {
        if (tint == UNTINTED) return argb;
        if (argb == UNTINTED) return tint;
        int color = 0;
        for (int shift = 0; shift < 32; shift += 8) color |= (argb >>> shift & 0xFF) * (tint >>> shift & 0xFF) / 255 << shift;
        return color;
    }
}
