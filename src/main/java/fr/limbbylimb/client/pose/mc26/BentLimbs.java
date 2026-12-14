package fr.limbbylimb.client.pose.mc26;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.limbbylimb.client.pose.PoseReadout;
import fr.limbbylimb.limb.BodyFrame;
import fr.limbbylimb.limb.Limb;
import fr.limbbylimb.mixin.client.mc26.pose.ModelPartAccessor;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draws the limbs of a player model as their {@link LimbPose} says (26.x): a missing limb (or head) not at all,
 * a posed limb turned towards its target and bent at its elbow or knee. Called by the mixins of
 * {@code mixin.client.mc26.pose} when the model is posed ({@link #pose}) and drawn ({@link #draw}),
 * for the player model and for the armour models drawn over it, which share its limbs' layout.
 *
 * <p>A bent limb is cut half way down (the elbow or knee): each face of each box of the limb and of its
 * outer layer is split into its upper and lower halves, texture included, so the skin of each segment
 * is the matching half of the vanilla limb's. The lower half turns about the joint's axis. The two
 * halves meet on the plane that halves the bend (a mitred joint): no gap on the outside of the bend,
 * no overlap on the inside, and the joint's own texture row shared by both. The lengths along the
 * limb's axis are kept; only the faces' edges at the joint lean.
 */
public final class BentLimbs {

    private BentLimbs() {}

    /**
     * Called at the end of {@code PlayerModel.setupAnim}: hides missing limbs and turns posed ones,
     * blended with the vanilla pose vanilla has just set ({@link LimbPose#blend}).
     */
    public static void pose(PlayerModel model, LimbPose pose) {
        // Vanilla never shows the head again once hidden (the models are shared): set it every time.
        model.head.visible = pose.isPresent(Limb.HEAD);
        for (Limb limb : Limb.LIMBS) {
            ModelPart part = part(model, limb);
            if (!pose.isPresent(limb)) {
                part.visible = false;
                continue;
            }
            if (pose.weight(limb) > 0) pose.blend(limb, part);
        }
        if (PoseReadout.isRecordingFrames()) record(model, pose);
    }

    /** Records the limbs as posed, for the automatic test ({@link PoseReadout#recordFrame}). */
    private static void record(PlayerModel model, LimbPose pose) {
        BodyFrame frame = pose.frame();
        PoseReadout.DrawnLimb[] limbs = new PoseReadout.DrawnLimb[Limb.LIMBS.size()];
        for (Limb limb : Limb.LIMBS) {
            ModelPart part = part(model, limb);
            Quaternionf rotation = new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot);
            Vector3f pivot = new Vector3f(part.x, part.y, part.z);
            float axisX = limb.axisX(pose.slimArms());
            float bend = pose.drawnBend(limb);
            float scale = pose.drawnLengthScale(limb);
            float jointY = limb.jointY() * scale;
            float lower = (limb.endY() - limb.jointY()) * scale;
            Vector3f joint = rotation.transform(new Vector3f(axisX, jointY, 0)).add(pivot);
            Vector3f end = rotation.transform(new Vector3f(axisX, jointY + lower * (float) Math.cos(bend), lower * (float) Math.sin(bend))).add(pivot);
            limbs[limb.ordinal()] = new PoseReadout.DrawnLimb(pose.isPresent(limb), pose.weight(limb), pose.isSolved(limb), bend, scale,
                    frame.toWorld(pivot), frame.toWorld(joint), frame.toWorld(end), pose.target(limb));
        }
        PoseReadout.recordFrame(pose, new PoseReadout.DrawnFrame(pose.entityId(), pose.isLocal(), pose.time(), frame.feet(), frame.bodyYaw(), limbs));
    }

    /** True if some limb of {@code model} must be drawn bent: those are then hidden for vanilla's draw and drawn by {@link #drawBent}. */
    public static boolean hideBent(PlayerModel model, LimbPose pose, boolean[] hidden) {
        boolean any = false;
        for (Limb limb : Limb.LIMBS) {
            ModelPart part = part(model, limb);
            boolean bent = pose.weight(limb) > 0 && part.visible;
            hidden[limb.ordinal()] = bent;
            if (bent) {
                part.visible = false;
                any = true;
            }
        }
        return any;
    }

    /** Draws the limbs {@link #hideBent} hid, and shows them again. */
    public static void drawBent(PlayerModel model, LimbPose pose, boolean[] hidden, PoseStack poseStack, VertexConsumer buffer,
                                int light, int overlay, int color) {
        for (Limb limb : Limb.LIMBS) {
            if (!hidden[limb.ordinal()]) continue;
            ModelPart part = part(model, limb);
            part.visible = true;
            poseStack.pushPose();
            model.root().translateAndRotate(poseStack);
            drawPart(part, limb.jointY(), pose.drawnBend(limb), pose.drawnLengthScale(limb), poseStack, buffer, light, overlay, color);
            poseStack.popPose();
        }
    }

    /**
     * Called at the end of {@code PlayerModel.translateToHand}: an item held in a bent arm follows its
     * forearm.
     */
    public static void toForearm(LimbPose pose, HumanoidArm arm, PoseStack poseStack) {
        Limb limb = arm == HumanoidArm.RIGHT ? Limb.RIGHT_ARM : Limb.LEFT_ARM;
        float bend = pose.drawnBend(limb);
        float scale = pose.drawnLengthScale(limb);
        if (bend == 0 && scale == 1.0F) return;
        // The hand at the end of the forearm: the joint moved down the longer upper arm, the forearm longer too.
        poseStack.translate(0, limb.jointY() * scale / 16.0F, 0);
        poseStack.rotate(new Quaternionf().rotationX(bend));
        poseStack.translate(0, (-limb.jointY() + (scale - 1.0F) * (limb.endY() - limb.jointY())) / 16.0F, 0);
    }

    private static ModelPart part(PlayerModel model, Limb limb) {
        return switch (limb) {
            case RIGHT_ARM -> model.rightArm;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_LEG -> model.rightLeg;
            case LEFT_LEG -> model.leftLeg;
            case HEAD -> model.head;
        };
    }

    /**
     * A limb part and its children (the outer layer), in the part's own space where the joint is at
     * {@code jointY}, all below the pivot {@code lengthScale} times as long (texture stretched with it).
     */
    private static void drawPart(ModelPart part, float jointY, float bend, float lengthScale, PoseStack poseStack, VertexConsumer buffer,
                                 int light, int overlay, int color) {
        if (!part.visible) return;
        poseStack.pushPose();
        part.translateAndRotate(poseStack);
        if (!part.skipDraw) {
            Joint joint = new Joint(jointY, bend, lengthScale);
            for (ModelPart.Cube cube : ((ModelPartAccessor) (Object) part).limbbylimb$cubes()) {
                for (ModelPart.Polygon polygon : cube.polygons) joint.emit(polygon, poseStack.last(), buffer, light, overlay, color);
            }
        }
        for (ModelPart child : ((ModelPartAccessor) (Object) part).limbbylimb$children().values()) {
            drawPart(child, jointY, bend, lengthScale, poseStack, buffer, light, overlay, color);
        }
        poseStack.popPose();
    }

    /** The cut at a joint: splits faces, turns their lower halves, mitres the seam. */
    private static final class Joint {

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

        Joint(float jointY, float bend, float lengthScale) {
            this.cutY = jointY;
            this.jointY = jointY * lengthScale;
            this.lengthScale = lengthScale;
            this.bend = bend;
            this.miter = (float) Math.tan(bend / 2);
            this.turn = new Quaternionf().rotationX(bend);
        }

        void emit(ModelPart.Polygon polygon, PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color) {
            ModelPart.Vertex[] vertices = polygon.vertices();
            int upperCount = 0;
            int lowerCount = 0;
            for (int i = 0; i < vertices.length; i++) {
                ModelPart.Vertex a = vertices[i];
                ModelPart.Vertex b = vertices[(i + 1) % vertices.length];
                boolean aUpper = a.y() <= cutY;
                if (aUpper) {
                    if (upperCount < 4) upper[upperCount++] = vertex(a.x(), lengthened(a.y()), a.z(), a.u(), a.v());
                } else if (lowerCount < 4) {
                    lowerOwn[lowerCount] = true;
                    lower[lowerCount++] = vertex(a.x(), lengthened(a.y()), a.z(), a.u(), a.v());
                }
                if (aUpper != (b.y() <= cutY)) {
                    float t = (cutY - a.y()) / (b.y() - a.y());
                    float z = a.z() + (b.z() - a.z()) * t;
                    float[] seam = vertex(a.x() + (b.x() - a.x()) * t, jointY - z * miter, z,
                            a.u() + (b.u() - a.u()) * t, a.v() + (b.v() - a.v()) * t);
                    if (upperCount < 4) upper[upperCount++] = seam;
                    if (lowerCount < 4) {
                        lowerOwn[lowerCount] = false;
                        lower[lowerCount++] = seam;
                    }
                }
            }
            Vector3f normal = new Vector3f(polygon.normal());
            if (upperCount == 4) quad(upper, null, normal, pose, buffer, light, overlay, color);
            if (lowerCount == 4) quad(lower, lowerOwn, turn.transform(new Vector3f(normal)), pose, buffer, light, overlay, color);
        }

        private void quad(float[][] corners, boolean[] turned, Vector3f normal, PoseStack.Pose pose, VertexConsumer buffer,
                          int light, int overlay, int color) {
            Matrix4f matrix = pose.pose();
            Vector3f n = pose.transformNormal(normal, new Vector3f());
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
                buffer.addVertex(position.x, position.y, position.z, color, c[3], c[4], overlay, light, n.x, n.y, n.z);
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
}
