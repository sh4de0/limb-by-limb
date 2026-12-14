package fr.limbbylimb.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.limbbylimb.client.render.ModelFace;
import fr.limbbylimb.client.render.Poses;
import fr.limbbylimb.client.render.Vertices;
import fr.limbbylimb.limb.Limb;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

//? if >=26.1 {
/*import fr.limbbylimb.client.render.mc26.ModelGeometry;
*///?} else {
import fr.limbbylimb.client.render.mc1.ModelGeometry;
//?}

/**
 * A limb drawn bent at its elbow or knee, from the vanilla part's own boxes (each generation's
 * {@code BentLimbs} calls it). The limb is cut half way down (the joint): each face of each box of the
 * limb and of its outer layer is split into its upper and lower halves, texture included, so the skin of
 * each segment is the matching half of the vanilla limb's. The lower half turns about the joint's axis.
 * The two halves meet on the plane that halves the bend (a mitred joint): no gap on the outside of the
 * bend, no overlap on the inside, and the joint's own texture row shared by both. The lengths along the
 * limb's axis are kept; only the faces' edges at the joint lean.
 */
public final class LimbJoint {

    /** The joint's height on the vanilla limb, where its faces are cut, and as drawn (lengthened). */
    private final float cutY;
    private final float jointY;
    private final float lengthScale;
    private final float bend;
    private final float miter;
    private final Quaternionf turn;
    private final float[][] upper = new float[4][];
    private final float[][] lower = new float[4][];
    /** Whether each vertex of {@link #lower} is the lower half's own (to turn) or one of the seam's (already placed). */
    private final boolean[] lowerOwn = new boolean[4];

    private LimbJoint(float jointY, float bend, float lengthScale) {
        this.cutY = jointY;
        this.jointY = jointY * lengthScale;
        this.lengthScale = lengthScale;
        this.bend = bend;
        this.miter = (float) Math.tan(bend / 2);
        this.turn = new Quaternionf().rotationX(bend);
    }

    /**
     * Draws a limb part and its children (the outer layer), in the part's own space where the joint is at
     * {@code jointY}, bent by {@code bend} (radians), all below the pivot {@code lengthScale} times as long
     * (texture stretched with it).
     */
    public static void drawPart(ModelPart part, float jointY, float bend, float lengthScale, PoseStack poseStack, VertexConsumer buffer,
                                int light, int overlay, int color) {
        if (!part.visible) return;
        poseStack.pushPose();
        part.translateAndRotate(poseStack);
        if (!part.skipDraw) {
            LimbJoint joint = new LimbJoint(jointY, bend, lengthScale);
            for (ModelPart.Cube cube : ModelGeometry.cubes(part)) {
                for (ModelFace face : ModelGeometry.faces(cube)) joint.emit(face, poseStack.last(), buffer, light, overlay, color);
            }
        }
        for (ModelPart child : ModelGeometry.children(part).values()) {
            drawPart(child, jointY, bend, lengthScale, poseStack, buffer, light, overlay, color);
        }
        poseStack.popPose();
    }

    /**
     * Moves {@code poseStack}, at the hand of {@code arm} as vanilla holds an item there, to the end of its
     * forearm bent by {@code bend} and {@code lengthScale} times as long: the item follows the forearm.
     */
    public static void toForearm(Limb arm, float bend, float lengthScale, PoseStack poseStack) {
        if (bend == 0 && lengthScale == 1.0F) return;
        // The hand at the end of the forearm: the joint moved down the longer upper arm, the forearm longer too.
        poseStack.translate(0, arm.jointY() * lengthScale / 16.0F, 0);
        Poses.rotate(poseStack, new Quaternionf().rotationX(bend));
        poseStack.translate(0, (-arm.jointY() + (lengthScale - 1.0F) * (arm.endY() - arm.jointY())) / 16.0F, 0);
    }

    private void emit(ModelFace face, PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color) {
        float[][] vertices = face.corners();
        int upperCount = 0;
        int lowerCount = 0;
        for (int i = 0; i < vertices.length; i++) {
            float[] a = vertices[i];
            float[] b = vertices[(i + 1) % vertices.length];
            boolean aUpper = a[1] <= cutY;
            if (aUpper) {
                if (upperCount < 4) upper[upperCount++] = vertex(a[0], lengthened(a[1]), a[2], a[3], a[4]);
            } else if (lowerCount < 4) {
                lowerOwn[lowerCount] = true;
                lower[lowerCount++] = vertex(a[0], lengthened(a[1]), a[2], a[3], a[4]);
            }
            if (aUpper != (b[1] <= cutY)) {
                float t = (cutY - a[1]) / (b[1] - a[1]);
                float z = a[2] + (b[2] - a[2]) * t;
                float[] seam = vertex(a[0] + (b[0] - a[0]) * t, jointY - z * miter, z, a[3] + (b[3] - a[3]) * t, a[4] + (b[4] - a[4]) * t);
                if (upperCount < 4) upper[upperCount++] = seam;
                if (lowerCount < 4) {
                    lowerOwn[lowerCount] = false;
                    lower[lowerCount++] = seam;
                }
            }
        }
        Vector3f normal = new Vector3f(face.normal());
        if (upperCount == 4) quad(upper, null, normal, pose, buffer, light, overlay, color);
        if (lowerCount == 4) quad(lower, lowerOwn, turn.transform(new Vector3f(normal)), pose, buffer, light, overlay, color);
    }

    private void quad(float[][] corners, boolean[] turned, Vector3f normal, PoseStack.Pose pose, VertexConsumer buffer,
                      int light, int overlay, int color) {
        Matrix4f matrix = pose.pose();
        Vector3f n = Vertices.normal(pose, normal, new Vector3f());
        Vector3f position = new Vector3f();
        for (int i = 0; i < 4; i++) {
            float[] c = corners[i];
            position.set(c[0], c[1], c[2]);
            if (turned != null && turned[i] && bend != 0) {
                position.sub(0, jointY, 0);
                turn.transform(position);
                position.add(0, jointY, 0);
            }
            matrix.transformPosition(position.x / 16.0F, position.y / 16.0F, position.z / 16.0F, position);
            Vertices.put(buffer, position.x, position.y, position.z, color, c[3], c[4], overlay, light, n.x, n.y, n.z);
        }
    }

    /** Below the pivot, the limb is drawn {@link #lengthScale} times as long. */
    private float lengthened(float y) {
        return y > 0 ? y * lengthScale : y;
    }

    private static float[] vertex(float x, float y, float z, float u, float v) {
        return new float[] {x, y, z, u, v};
    }
}
