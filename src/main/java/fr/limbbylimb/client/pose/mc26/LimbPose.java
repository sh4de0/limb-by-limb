package fr.limbbylimb.client.pose.mc26;

import fr.limbbylimb.client.pose.PoseReadout;
import fr.limbbylimb.client.pose.CrawlStroke;
import fr.limbbylimb.client.limb.LimbPresence;
import fr.limbbylimb.client.pose.TwoBoneIk;
import fr.limbbylimb.client.grab.mc26.GrabPose;
import fr.limbbylimb.limb.BodyFrame;
import fr.limbbylimb.limb.Limb;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.Arrays;

/**
 * The limbs of one player as the frame draws them (26.x), carried by its render state
 * ({@link Holder}, added by {@code mixin.client.mc26.pose.AvatarRenderStateMixin}): for each limb,
 * whether it is there (the head too), and while it is posed by the mod, its blend with the vanilla motion
 * and where its end goes (model pixels), taken at extraction ({@link #extract}): a grabber's hands from
 * {@link GrabPose}, or, for a player crawling without legs, the arms' {@link CrawlStroke}. When the model
 * is posed, each such limb is blended with the vanilla pose and solved ({@link #blend}); drawing only
 * reads the result ({@link BentLimbs}).
 */
public final class LimbPose {

    /** What the player's render state carries. */
    public interface Holder {
        LimbPose limbbylimb$limbPose();
    }

    private static final int LIMBS = Limb.values().length;
    /** Elbows point down, back and out; knees forwards and a little out (model space). */
    private static final Vector3fc RIGHT_ELBOW_POLE = new Vector3f(-0.7F, 0.6F, 0.4F).normalize();
    private static final Vector3fc LEFT_ELBOW_POLE = new Vector3f(0.7F, 0.6F, 0.4F).normalize();
    private static final Vector3fc RIGHT_KNEE_POLE = new Vector3f(-0.2F, -0.2F, -1.0F).normalize();
    private static final Vector3fc LEFT_KNEE_POLE = new Vector3f(0.2F, -0.2F, -1.0F).normalize();
    /** The head's height (blocks at scale 1): its 8 pixels. */
    private static final double HEAD_HEIGHT = 8.0F * Limb.PIXEL;

    private final boolean[] present = new boolean[LIMBS];
    private final float[] weight = new float[LIMBS];
    /** Where each posed limb's end goes: in the world, as sampled, and in the placed model's pixels. */
    private final Vec3[] target = new Vec3[LIMBS];
    private final Vector3f[] modelTarget = new Vector3f[LIMBS];
    /** Where a crawling arm's hand goes, in model pixels already; null when not crawling. */
    private final Vector3f[] crawlTarget = new Vector3f[LIMBS];
    private final float[] bend = new float[LIMBS];
    /** How long each limb is drawn while it is posed (multiplier of each segment; a grabber's arms grow). */
    private final float[] lengthScale = new float[LIMBS];
    /** Whether each limb's pose was solved for this frame. */
    private final boolean[] solved = new boolean[LIMBS];
    private Vec3 offset = Vec3.ZERO;
    private BodyFrame frame = new BodyFrame(Vec3.ZERO, 0, 1);
    private boolean slim;
    private int entityId;
    private int variantSeed;
    private boolean local;
    private float time;

    public LimbPose() {
        Arrays.fill(present, true);
    }

    public static LimbPose of(AvatarRenderState state) {
        return ((Holder) state).limbbylimb$limbPose();
    }

    /**
     * {@code state} has just been extracted for {@code player}: takes its posed limbs at {@code partialTick}
     * and moves the model by their offset. A missing limb's held item goes with it.
     */
    public static void extract(Entity player, AvatarRenderState state, float partialTick, boolean local) {
        LimbPose pose = of(state);
        pose.entityId = player.getId();
        pose.variantSeed = player.getUUID().hashCode();
        pose.local = local;
        pose.time = player.tickCount + partialTick;
        pose.present[Limb.HEAD.ordinal()] = LimbPresence.isPresent(player, Limb.HEAD);
        pose.weight[Limb.HEAD.ordinal()] = 0;
        pose.target[Limb.HEAD.ordinal()] = null;
        pose.lengthScale[Limb.HEAD.ordinal()] = 1.0F;
        for (Limb limb : Limb.LIMBS) {
            int i = limb.ordinal();
            pose.present[i] = LimbPresence.isPresent(player, limb);
            pose.weight[i] = 0;
            pose.target[i] = null;
            pose.lengthScale[i] = 1.0F;
        }
        // A grabber's hands go where the grab puts them (on the held body).
        GrabPose grab = GrabPose.of(state);
        for (Limb arm : new Limb[] {Limb.RIGHT_ARM, Limb.LEFT_ARM}) {
            int i = arm.ordinal();
            Vec3 hand = grab.handTarget(arm);
            if (hand == null || !pose.present[i]) continue;
            pose.weight[i] = grab.handWeight(arm);
            pose.target[i] = hand;
            pose.lengthScale[i] = grab.armScale();
        }
        boolean crawling = state.isVisuallySwimming && !state.isInWater
                && !pose.present[Limb.RIGHT_LEG.ordinal()] && !pose.present[Limb.LEFT_LEG.ordinal()];
        boolean bothArms = pose.present[Limb.RIGHT_ARM.ordinal()] && pose.present[Limb.LEFT_ARM.ordinal()];
        for (Limb limb : Limb.LIMBS) {
            int i = limb.ordinal();
            boolean crawlingArm = crawling && limb.isArm() && pose.present[i];
            pose.crawlTarget[i] = crawlingArm ? CrawlStroke.hand(limb, state.walkAnimationPos, bothArms) : null;
            if (crawlingArm) pose.weight[i] = state.swimAmount;
        }
        if (!pose.present[Limb.RIGHT_ARM.ordinal()]) state.rightHandItemState.clear();
        if (!pose.present[Limb.LEFT_ARM.ordinal()]) state.leftHandItemState.clear();
        if (!pose.present[Limb.HEAD.ordinal()]) withoutHead(state);
        pose.offset = crawling ? new Vec3(0, -CrawlStroke.bodyDrop() * state.scale * state.swimAmount, 0) : Vec3.ZERO;
        pose.place(state, local);
    }

    /** Takes off what sits on a missing head: helmet, worn block or skull, ears; the name floats where the head was. */
    private static void withoutHead(AvatarRenderState state) {
        state.headEquipment = ItemStack.EMPTY;
        state.headItem.clear();
        state.wornHeadType = null;
        state.wornHeadProfile = null;
        state.heldOnHead.clear();
        state.showExtraEars = false;
        if (state.nameTagAttachment != null) state.nameTagAttachment = state.nameTagAttachment.subtract(0.0, HEAD_HEIGHT * state.scale, 0.0);
    }

    /**
     * {@code state}'s place was set again after extraction (the first-person body, under the camera):
     * moves it by the pose's offset again and aims the limbs from there.
     */
    public static void refit(AvatarRenderState state) {
        of(state).place(state, true);
    }

    /** Moves the model by the offset and puts the posed limbs' targets in its space. */
    private void place(AvatarRenderState state, boolean local) {
        state.x += offset.x;
        state.y += offset.y;
        state.z += offset.z;
        slim = state.skin.model() == PlayerModelType.SLIM;
        frame = new BodyFrame(new Vec3(state.x, state.y, state.z), state.bodyRot, state.scale);
        for (int i = 0; i < LIMBS; i++) {
            solved[i] = false;
            // A limb without a target this frame is not drawn posed at all, whatever its weight.
            if (target[i] == null && crawlTarget[i] == null) weight[i] = 0;
            modelTarget[i] = weight[i] <= 0 ? null : crawlTarget[i] != null ? crawlTarget[i] : frame.toModel(target[i]);
            if (local && weight[i] <= 0 && i < Limb.LIMBS.size()) PoseReadout.record(Limb.LIMBS.get(i), 0, null, null, null);
        }
        if (local) PoseReadout.recordChangesModel(changesModel());
    }

    /**
     * Turns and bends {@code part}, which vanilla has just posed, towards {@code limb}'s pose by its
     * weight: its end goes from vanilla's towards the target (round the pivot, not through it), the side
     * its joint sticks out to from vanilla's towards the pose's pole, its pivot from vanilla's to the
     * rest pivot the target was aimed from, and the limb is solved for that blend. Blending the two
     * rotations instead would jump: with the pose's twist they are at times half a turn apart, where
     * the shortest way between them flips from one side to the other. For the local player, records the
     * result for the automatic test.
     */
    void blend(Limb limb, ModelPart part) {
        int i = limb.ordinal();
        float w = weight[i];
        float axisX = limb.axisX(slim);
        Quaternionf vanilla = new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot);
        Vector3f vanillaPivot = new Vector3f(part.x, part.y, part.z);
        Vector3f vanillaReach = vanilla.transform(new Vector3f(axisX, limb.endY(), 0));
        Vector3f vanillaPole = vanilla.transform(TwoBoneIk.jointSide(limb, new Vector3f()));

        Vector3f pivot = vanillaPivot.lerp(limb.pivot(), w, new Vector3f());
        Vector3f reach = aroundPivot(vanillaReach, new Vector3f(modelTarget[i]).sub(limb.pivot()), w);
        Vector3f pole = vanillaPole.lerp(pole(limb), w, new Vector3f());
        if (pole.lengthSquared() < 1.0E-6F) pole.set(pole(limb));
        TwoBoneIk.Solution solution = TwoBoneIk.solve(limb, axisX, pivot, reach.add(pivot), pole, lengthScale[i]);
        part.setRotation(solution.xRot(), solution.yRot(), solution.zRot());
        part.setPos(pivot.x, pivot.y, pivot.z);
        bend[i] = solution.bend();
        solved[i] = true;

        if (local) {
            Quaternionf rotation = new Quaternionf().rotationZYX(solution.zRot(), solution.yRot(), solution.xRot());
            float jointY = limb.jointY() * lengthScale[i];
            float lower = (limb.endY() - limb.jointY()) * lengthScale[i];
            Vector3f joint = rotation.transform(new Vector3f(axisX, jointY, 0)).add(pivot);
            Vector3f end = rotation.transform(new Vector3f(axisX, jointY + lower * Mth.cos(bend[i]), lower * Mth.sin(bend[i]))).add(pivot);
            PoseReadout.record(limb, w, frame.toWorld(pivot), frame.toWorld(joint), frame.toWorld(end));
        }
    }

    /** Between {@code from} and {@code to} (both from the pivot) by {@code t}: the direction turns, the length goes straight. */
    private static Vector3f aroundPivot(Vector3f from, Vector3f to, float t) {
        float fromLength = from.length();
        float toLength = to.length();
        float length = Mth.lerp(t, fromLength, toLength);
        if (fromLength < 1.0E-4F || toLength < 1.0E-4F) return from.lerp(to, t, new Vector3f());
        Vector3f a = new Vector3f(from).div(fromLength);
        Vector3f b = new Vector3f(to).div(toLength);
        float angle = (float) Math.acos(Mth.clamp(a.dot(b), -1.0F, 1.0F));
        if (angle < 1.0E-3F) return a.mul(length);
        // Half a turn apart, any way round is as good: turn about an axis square to the first.
        Vector3f axis = new Vector3f(a).cross(b);
        if (axis.lengthSquared() < 1.0E-8F) axis.set(Math.abs(a.x) < 0.9F ? 1 : 0, Math.abs(a.x) < 0.9F ? 0 : 1, 0).cross(a);
        axis.normalize();
        return a.rotateAxis(angle * t, axis.x, axis.y, axis.z).normalize().mul(length);
    }

    private static Vector3fc pole(Limb limb) {
        return switch (limb) {
            case RIGHT_ARM -> RIGHT_ELBOW_POLE;
            case LEFT_ARM -> LEFT_ELBOW_POLE;
            case RIGHT_LEG -> RIGHT_KNEE_POLE;
            case LEFT_LEG -> LEFT_KNEE_POLE;
            case HEAD -> throw new IllegalArgumentException("the head is never posed");
        };
    }

    public boolean isPresent(Limb limb) {
        return present[limb.ordinal()];
    }

    /** How much {@code limb} follows its pose rather than its vanilla motion (0: not at all). */
    public float weight(Limb limb) {
        int i = limb.ordinal();
        return present[i] ? weight[i] : 0;
    }

    /** Where {@code limb}'s end is aimed this frame (world), null while it is not posed. */
    @Nullable
    Vec3 target(Limb limb) {
        return weight(limb) > 0 ? target[limb.ordinal()] : null;
    }

    /** The bend of {@code limb}'s elbow or knee as drawn (radians; 0, vanilla's straight limb, while it is not posed). */
    public float drawnBend(Limb limb) {
        return weight(limb) > 0 ? bend[limb.ordinal()] : 0;
    }

    /** How long {@code limb} is drawn (multiplier of each segment; 1, vanilla's, while it is not posed). */
    public float drawnLengthScale(Limb limb) {
        return weight(limb) > 0 ? lengthScale[limb.ordinal()] : 1.0F;
    }

    /** Where the model is drawn this frame. */
    BodyFrame frame() {
        return frame;
    }

    boolean slimArms() {
        return slim;
    }

    boolean isSolved(Limb limb) {
        return solved[limb.ordinal()];
    }

    int entityId() {
        return entityId;
    }

    /** The same for a player on every client (from their UUID): picks how their stumps are torn. */
    public int variantSeed() {
        return variantSeed;
    }

    boolean isLocal() {
        return local;
    }

    /** The frame's time, in ticks: the player's tick count plus the partial tick. */
    float time() {
        return time;
    }

    /** Does any limb differ from the vanilla model (posed, or missing)? */
    public boolean changesModel() {
        for (int i = 0; i < LIMBS; i++) if (!present[i] || weight[i] > 0) return true;
        return false;
    }
}
