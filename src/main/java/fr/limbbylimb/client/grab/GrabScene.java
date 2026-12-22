package fr.limbbylimb.client.grab;

import fr.limbbylimb.client.body.BodyView;
import fr.limbbylimb.client.limb.LimbPresence;
import fr.limbbylimb.client.pose.TwoBoneIk;
import fr.limbbylimb.client.gore.GoreTuning;
import fr.limbbylimb.client.gore.HeadPlacement;
import fr.limbbylimb.client.gore.TearEffects;
import fr.limbbylimb.grab.GrabGeometry;
import fr.limbbylimb.grab.GrabTuning;
import fr.limbbylimb.limb.BodyFrame;
import fr.limbbylimb.limb.BodyKind;
import fr.limbbylimb.limb.Limb;
import fr.limbbylimb.limb.LimbBodies;
import fr.limbbylimb.limb.LimbTuning;
import fr.limbbylimb.limb.SeveredLimb;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * One frame of a grab, worked out from the hold ({@link GrabClient.Hold}) and the two players at the
 * frame's partial tick, the same way for the grabber's model and the held player's (so the hands land
 * on the body as drawn) and on every client (from the same times, the same positions). Simulates only:
 * the renderer reads it ({@code client.grab.mc26.GrabPose}).
 *
 * <p>The held player hangs in front of the grabber, lifted, swinging with the grabber's moves, legs
 * kicking and arms thrashing. A tear: the hand nearest the limb leaves the ribs and grips it (reach),
 * pushes it in (wind-up), pulls while the limb holds and gives little by little ({@link LimbTear}), the
 * body dragged, twisted and shaken, the grabber braced against it (tension); at the snap the limb is gone,
 * the hand carries on with the pull and comes back to the ribs, the body sways back. The head: the hand grips the top of it, pushes it down, pulls it up while the neck stretches
 * and the body hangs from it; at the snap it comes off in the hand, which pulls the spine out of the
 * body (the spine itself is {@code client.gore.Decapitations}'), holds it up and throws it, while the
 * headless body goes limp. A split: the body is set down on its feet, both hands take the skull, one on
 * each side, and pull it apart: the tear runs down the middle to the crotch, each half bending away from
 * the other as it goes ({@link SplitPose}), then the halves fall to either side. Everything is a smooth
 * function of time: no frame jumps.
 */
public final class GrabScene {

    private static final int LIMBS = Limb.values().length;
    private static final Vector3fc DOWN = new Vector3f(0.0F, 1.0F, 0.0F);
    private static final Vector3fc HEAD_GRIP = new Vector3f(0.0F, GrabAnimationTuning.HEAD_GRIP_Y, GrabAnimationTuning.HEAD_GRIP_Z);
    /** The model's flip (x and y), as a turn: half a turn about z. */
    private static final Quaternionfc FLIP = new Quaternionf().rotationZ((float) Math.PI);

    /** Whether the held player is drawn held (false once let go: only their limbs blend back). */
    final boolean holdsBody;
    final HeldFrame heldFrame;
    /** How much the held player's limbs follow this pose rather than their own motion. */
    final float heldWeight;
    final boolean[] posed = new boolean[LIMBS];
    final Vector3f[] rotation = new Vector3f[LIMBS];
    final float[] stretch = new float[LIMBS];
    /** The grabber's hands: where each goes (world) and how much it follows that (indexed by {@link Limb#ordinal()}, arms only). */
    final Vec3[] handTarget = new Vec3[LIMBS];
    final float[] handWeight = new float[LIMBS];
    /** The grabber's hands in the grabber's model pixels, kept by the hold to let go smoothly. */
    final Vector3f[] handModel = new Vector3f[LIMBS];
    /** The view's roll for the two players (degrees). */
    final float cameraRoll;
    /** How long the grabber's arms are drawn (multiplier of each segment; 1: as vanilla). */
    final float armScale;
    /** A head being pulled while still on: its pivot's move (model pixels), its turn, and how much the pull holds it. */
    @Nullable
    Vector3f headOffset;
    Quaternionf headTurn = new Quaternionf();
    float headWeight;
    /** A head torn off, in the tearing hand, and where the hand grips it (world). */
    @Nullable
    HeadPlacement heldHead;
    @Nullable
    Vec3 headGrip;
    @Nullable
    Limb tearingHand;
    /** A split under way: how the held body is bent, and where the tear is (world, the front of the body at the hinge). */
    @Nullable
    SplitPose split;
    @Nullable
    Vec3 splitTear;
    /** A limb being torn off (or just gone), and where its joint opens (world). */
    @Nullable
    LimbTear limbTear;
    @Nullable
    Vec3 limbTearPoint;
    /** The limb as the pull held it when it went, which its severed twin goes on from. */
    @Nullable
    private Quaternionf snappedTurn;
    @Nullable
    private Vector3f snappedOffset;
    /** How far the grabber braces, feet apart (0 to 1), the foot on their right in front or not. */
    float brace;
    boolean rightFootFirst;

    private GrabScene(boolean holdsBody, HeldFrame heldFrame, float heldWeight, float cameraRoll, float armScale) {
        this.holdsBody = holdsBody;
        this.heldFrame = heldFrame;
        this.heldWeight = heldWeight;
        this.cameraRoll = cameraRoll;
        this.armScale = armScale;
    }

    public float armScale() {
        return armScale;
    }

    /** The grabber's arms grown by {@code growth} (0 to 1), if the server lets them grow. */
    private static float armScale(float growth) {
        return GrabGeometry.longArms() ? 1.0F + (GrabTuning.ARM_LENGTH_FACTOR - 1.0F) * growth : 1.0F;
    }

    public boolean holdsBody() {
        return holdsBody;
    }

    public HeldFrame heldFrame() {
        return heldFrame;
    }

    public float heldWeight() {
        return heldWeight;
    }

    /** {@code limb}'s rotation ({@code ModelPart} angles, radians) while it is posed by the grab, else null. */
    @Nullable
    public Vector3fc rotation(Limb limb) {
        return posed[limb.ordinal()] ? rotation[limb.ordinal()] : null;
    }

    /** How much {@code limb} is stretched along its length (1: not at all). */
    public float stretch(Limb limb) {
        return stretch[limb.ordinal()];
    }

    @Nullable
    public Vec3 handTarget(Limb arm) {
        return handTarget[arm.ordinal()];
    }

    public float handWeight(Limb arm) {
        return handWeight[arm.ordinal()];
    }

    public float cameraRoll() {
        return cameraRoll;
    }

    /** How far the held player's head, still on, is pulled from its place (model pixels), or null. */
    @Nullable
    public Vector3fc headOffset() {
        return headOffset;
    }

    public Quaternionf headTurn() {
        return headTurn;
    }

    /** How much the pull holds the head still on (0: its own motion). */
    public float headWeight() {
        return headWeight;
    }

    /** The head torn off the held player, in the grabber's hand this frame; null when it is not (yet, or any more). */
    @Nullable
    public HeadPlacement heldHead() {
        return heldHead;
    }

    /** Where the hand grips the torn-off head (world), null when it holds none. */
    @Nullable
    public Vec3 headGrip() {
        return headGrip;
    }

    /** How the held body is bent apart this frame, null when it is not being split. */
    @Nullable
    public SplitPose split() {
        return split;
    }

    /** Where the split is tearing the body this frame (world, at the hinge), null when it is not being split. */
    @Nullable
    public Vec3 splitTear() {
        return splitTear;
    }

    /** The limb being torn off this frame, or just gone (its shreds still springing back); null when there is none. */
    @Nullable
    public LimbTear limbTear() {
        return limbTear;
    }

    /** Where the joint of {@link #limbTear} opens (world). */
    @Nullable
    public Vec3 limbTearPoint() {
        return limbTearPoint;
    }

    /**
     * Where the limb that has just gone was held by the pull, on the body as drawn now: {@code center} (its
     * own space, model pixels) in the world, its turn as {@code limb.SeveredLimb} is drawn; null if none has.
     */
    @Nullable
    HeadPlacement snappedLimb(Vector3fc center) {
        if (limbTear == null || snappedTurn == null || snappedOffset == null) return null;
        Vector3f at = snappedTurn.transform(new Vector3f(center)).add(limbTear.limb().pivot()).add(snappedOffset);
        Quaternionf turn = heldFrame.rotation(new Quaternionf()).mul(FLIP).mul(snappedTurn).mul(FLIP);
        return new HeadPlacement(heldFrame.toWorld(at), turn, heldFrame.scale());
    }

    /** How far the grabber braces against a limb's pull, feet apart (0: standing as they do). */
    public float brace() {
        return brace;
    }

    /** {@code leg}'s turn when the grabber is fully braced ({@code ModelPart} angles, radians). */
    public Vector3f bracedLeg(Limb leg) {
        float forward = leg.isRight() == rightFootFirst ? -1.0F : 1.0F;
        return new Vector3f(forward * GrabAnimationTuning.BRACE_STEP, 0.0F, (leg.isRight() ? 1.0F : -1.0F) * GrabAnimationTuning.BRACE_SPREAD);
    }

    /** How much lower the grabber stands, braced (model pixels). */
    public float braceDrop() {
        return GrabAnimationTuning.BRACE_DROP * brace;
    }

    /** Where the tearing hand is aimed (world), null when nothing is being torn. */
    @Nullable
    public Vec3 tearingHandTarget() {
        return tearingHand == null ? null : handTarget[tearingHand.ordinal()];
    }

    /** The grab of {@code hold} at {@code partialTick}; {@code held} may be null once let go (or not seen yet). */
    static GrabScene compute(GrabClient.Hold hold, Player grabber, @Nullable LivingEntity held, float partialTick) {
        float now = GrabClient.time(partialTick);
        Vec3 grabberFeet = drawnFeet(grabber, partialTick);
        float grabberYaw = viewYaw(grabber, partialTick);
        float grabberScale = grabber.getScale();
        // The grabber's shoulders where their model is drawn: in first person, back under the camera.
        BodyKind kind = held != null ? TearEffects.kindOf(held) : BodyKind.FLESH;
        Tear tear = Tear.at(hold, kind, now);
        float brace = tear.limbTear == null ? 0.0F : tear.limbTear.brace
                * (1.0F - smooth(grabber.walkAnimation.speed(partialTick) / GrabAnimationTuning.BRACE_WALK_SPEED));
        // The grabber's shoulders, as low as they brace.
        double braceDrop = brace * GrabAnimationTuning.BRACE_DROP * Limb.PIXEL * grabberScale;
        BodyFrame grabberFrame = new BodyFrame(grabberFeet.add(viewShift(grabber)).subtract(0.0, braceDrop, 0.0), grabberYaw, grabberScale);
        float heldScale = held != null ? LimbBodies.frameScale(held) : 1.0F;
        float ageInTicks = held != null ? held.tickCount + partialTick : now;
        float struggleTime = now + hold.phaseSeed;

        if (hold.isReleased()) {
            float letGo = 1.0F - smooth((now - hold.releasedAt) / GrabAnimationTuning.RELEASE_TICKS);
            HeldFrame frame = new HeldFrame(held != null ? drawnFeet(held, partialTick) : grabberFeet, hold.releasedYaw, heldScale,
                    GoreTuning.JOLT_PIVOT_HEIGHT, new float[2], 0.0F, new float[2]);
            GrabScene scene = new GrabScene(false, frame, letGo, 0.0F, armScale(letGo));
            float limp = headless(held) ? 1.0F : 0.0F;
            for (Limb limb : Limb.LIMBS) scene.idle(limb, struggleTime, 1.0F, 0.0F, 0.0F, limp);
            if (hold.releasedTear != null) scene.limbBack(hold, kind, letGo);
            for (Limb arm : new Limb[] {Limb.RIGHT_ARM, Limb.LEFT_ARM}) {
                Vector3f model = hold.releasedHands[arm.ordinal()];
                if (model == null) continue;
                scene.handTarget[arm.ordinal()] = grabberFrame.toWorld(model);
                scene.handWeight[arm.ordinal()] = letGo;
            }
            return scene;
        }

        // Lifted from where they stood, turned to face the grabber.
        float lift = hold.fresh ? smooth((now - hold.start) / GrabAnimationTuning.LIFT_TICKS) : 1.0F;
        Vec3 liftOffset = hold.liftFrom.scale(1.0F - lift);
        Vec3 feet = GrabGeometry.heldFeet(grabberFeet, grabberYaw, grabberScale);
        float yaw = Mth.rotLerp(lift, hold.liftFromYaw, GrabGeometry.heldYaw(grabberYaw));

        if (hold.splitting) {
            return split(hold, now, grabberFeet, grabberYaw, grabberScale, grabberFrame, heldScale, struggleTime, yaw,
                    feet.add(liftOffset), new float[] {hold.swingRoll(partialTick), hold.swingPitch(partialTick)});
        }

        boolean head = tear.limb == Limb.HEAD;
        Vector3fc pull = tear.limb != null ? GrabGeometry.pullDirection(tear.limb) : DOWN;
        float shake = tear.tension * GrabAnimationTuning.SHAKE_PIXELS;
        Vector3f bodyShift = new Vector3f(pull).mul(tear.bodyDrag)
                .add(wave(now, 1.0F) * shake, wave(now, 1.7F) * shake * 0.6F, wave(now, 2.3F) * shake);

        float[] tilt = {hold.swingRoll(partialTick), hold.swingPitch(partialTick)};
        if (tear.limb != null && !head) {
            float lean = Math.signum(pull.x()) * (tear.limb.isArm() ? 1.0F : -1.0F) * GrabAnimationTuning.TENSION_LEAN * tear.twist;
            tilt[0] += lean + wave(now, 2.9F) * GrabAnimationTuning.SHAKE_DEGREES * tear.tension;
            yaw += twistSign(tear.limb, feet, yaw, heldScale) * GrabAnimationTuning.TENSION_TWIST * tear.twist;
        }
        float[] jolt = new float[2];
        if (held != null) TearEffects.jolt(held.getId(), ageInTicks, jolt);
        float tiltPivot = HeldFrame.heightOf(GrabAnimationTuning.TORSO_GRIP_Y);
        feet = feet.add(GrabGeometry.toWorldDirection(new BodyFrame(feet, yaw, heldScale), bodyShift));

        GrabScene draft = new GrabScene(true, new HeldFrame(feet, yaw, heldScale, GoreTuning.JOLT_PIVOT_HEIGHT, jolt, tiltPivot, tilt), 1.0F, 0.0F, 1.0F);
        Vector3f joint = null;
        float struggle = 1.0F + (GrabAnimationTuning.STRUGGLE_IN_TENSION - 1.0F) * tear.tension;
        // Headless, the body hangs limp: from the tear on, and for as long as it is held.
        float limp = head ? tear.limp : headless(held) ? 1.0F : 0.0F;
        for (Limb limb : Limb.LIMBS) draft.idle(limb, struggleTime, struggle, tilt[1], tilt[0], limp);
        Vector3f tornGrip = null;
        if (head) {
            tornGrip = tear.headGrip();
        } else if (tear.limb != null && !tear.snapped) {
            Quaternionf stump = draft.idleTurn(tear.limb).slerp(pulled(tear, now), tear.grip);
            Quaternionf piece = draft.pose(tear.limbTear, stump);
            tornGrip = grip(tear.limb, piece, tear.limbTear.stretch()).add(tear.limbTear.offset());
            joint = joint(tear.limb, stump).add(new Vector3f(tear.limbTear.offset()).mul(0.5F));
        } else if (tear.limb != null) {
            // Gone: what is left of it springs back from the pull. A stump turns by a share of the limb's own turn.
            int i = tear.limb.ordinal();
            Vector3f rest = new Vector3f(draft.rotation[i]).mul(GoreTuning.STUMP_SWING);
            Quaternionf stump = tear.limbTear.stumpAfterSnap(tear.snapStump, new Quaternionf().rotationZYX(rest.z, rest.y, rest.x));
            draft.rotation[i] = stump.getEulerAnglesZYX(new Vector3f()).div(GoreTuning.STUMP_SWING);
            joint = joint(tear.limb, stump);
        }
        // The hands, in the held player's model pixels.
        Vector3f[] handHeld = new Vector3f[LIMBS];
        for (Limb arm : new Limb[] {Limb.RIGHT_ARM, Limb.LEFT_ARM}) {
            // The grabber's right hand holds the held player's left side, facing them.
            float side = arm.isRight() ? 1.0F : -1.0F;
            Vector3f ribs = new Vector3f(side * GrabAnimationTuning.TORSO_GRIP_SIDE, GrabAnimationTuning.TORSO_GRIP_Y, GrabAnimationTuning.TORSO_GRIP_DEPTH);
            if (tear.limb != null && arm == tear.hand) ribs = tear.hand(ribs, tornGrip);
            else if (tear.limbTear != null) ribs.lerp(bracingHand(tear.limb, side), tear.limbTear.brace);
            handHeld[arm.ordinal()] = ribs;
        }

        // The arms grow as they reach out for the body, the body coming out with them.
        float armScale = armScale(lift);
        // Never further than the grabber's arms reach: the body comes closer instead (once lifted: on the
        // way up, the hands are still reaching).
        HeldFrame frame = new HeldFrame(feet, yaw, heldScale, GoreTuning.JOLT_PIVOT_HEIGHT, jolt, tiltPivot, tilt);
        Vec3 pulledIn = pullIn(frame, grabberFrame, handHeld, armScale, grabberScale);
        frame = new HeldFrame(feet.add(pulledIn).add(liftOffset), yaw, heldScale, GoreTuning.JOLT_PIVOT_HEIGHT, jolt, tiltPivot, tilt);

        GrabScene scene = new GrabScene(true, frame, hold.fresh ? lift : 1.0F, cameraRoll(tear, now), armScale);
        System.arraycopy(draft.posed, 0, scene.posed, 0, LIMBS);
        System.arraycopy(draft.rotation, 0, scene.rotation, 0, LIMBS);
        System.arraycopy(draft.stretch, 0, scene.stretch, 0, LIMBS);
        float grip = hold.fresh ? smooth((now - hold.start) / GrabAnimationTuning.LIFT_TICKS) : 1.0F;
        for (Limb arm : new Limb[] {Limb.RIGHT_ARM, Limb.LEFT_ARM}) {
            Vec3 target = frame.toWorld(handHeld[arm.ordinal()]);
            // Nor closer than the elbow can fold (the hand coming back past the shoulder).
            Vec3 shoulder = grabberFrame.toWorld(arm.pivot());
            double closest = TwoBoneIk.minReach(arm, arm.axisX(false), armScale) * Limb.PIXEL * grabberScale * GrabAnimationTuning.FOLD_MARGIN;
            double distance = target.distanceTo(shoulder);
            if (distance < closest && distance > 1.0E-4) target = shoulder.add(target.subtract(shoulder).scale(closest / distance));
            // Nor further than the arm reaches, should pulling the body in have fallen short.
            double farthest = TwoBoneIk.maxReach(arm, arm.axisX(false), armScale) * Limb.PIXEL * grabberScale;
            if (distance > farthest) target = shoulder.add(target.subtract(shoulder).scale(farthest / distance));
            scene.handTarget[arm.ordinal()] = target;
            scene.handWeight[arm.ordinal()] = grip;
            scene.handModel[arm.ordinal()] = grabberFrame.toModel(target);
        }
        if (tear.limb != null) scene.tearingHand = tear.hand;
        if (head) placeHead(scene, tear, frame, handHeld, now);
        if (tear.limbTear != null) {
            scene.limbTear = tear.limbTear;
            scene.limbTearPoint = frame.toWorld(joint);
            scene.brace = brace;
            scene.rightFootFirst = !tear.hand.isRight();
            if (tear.snapped) {
                scene.snappedTurn = tear.snapRotation;
                scene.snappedOffset = tear.snapOffset;
            }
            scene.agony(tear.limbTear, now);
        }
        return scene;
    }

    /** {@code limb}'s turn as it is posed so far. */
    private Quaternionf idleTurn(Limb limb) {
        Vector3f angles = rotation[limb.ordinal()];
        return new Quaternionf().rotationZYX(angles.z, angles.y, angles.x);
    }

    /** Poses the limb of {@code tear}, what holds it to the body turned by {@code stump}; returns the limb's own turn. */
    private Quaternionf pose(LimbTear tear, Quaternionf stump) {
        int i = tear.limb().ordinal();
        Quaternionf piece = tear.pieceTurn(stump);
        rotation[i] = piece.getEulerAnglesZYX(new Vector3f());
        stretch[i] = tear.stretch();
        posed[i] = true;
        return piece;
    }

    /** Let go in the middle of a limb's tear, the limb goes back into its joint as the arms do ({@code letGo}, 1 down to 0). */
    private void limbBack(GrabClient.Hold hold, BodyKind kind, float letGo) {
        limbTear = new LimbTear(hold.releasedTear, kind, hold.releasedTearFor * letGo, -1.0F);
        Quaternionf pulled = new Quaternionf().rotationTo(DOWN, GrabGeometry.pullDirection(hold.releasedTear));
        pose(limbTear, idleTurn(hold.releasedTear).slerp(pulled, limbTear.grip));
    }

    /** The pain of a limb's tear throws the held body's head back, away from the wound, tossing. */
    private void agony(LimbTear tear, float now) {
        float side = tear.limb().isRight() ? 1.0F : -1.0F;
        headOffset = new Vector3f();
        headTurn = new Quaternionf().rotationX(-GrabAnimationTuning.AGONY_BACK + 0.5F * GrabAnimationTuning.AGONY_TOSS * wave(now, 0.31F))
                .rotateZ(side * GrabAnimationTuning.AGONY_ROLL + GrabAnimationTuning.AGONY_TOSS * wave(now, 0.23F));
        headWeight = tear.agony;
    }

    /** Where the hand that does not pull pushes on the body (held player's model pixels), on its {@code side}. */
    private static Vector3f bracingHand(Limb torn, float side) {
        return torn.isArm()
                ? new Vector3f(side * GrabAnimationTuning.BRACE_CHEST_X, GrabAnimationTuning.BRACE_CHEST_Y, GrabAnimationTuning.BRACE_FRONT)
                : new Vector3f(side * GrabAnimationTuning.BRACE_HIP_X, GrabAnimationTuning.BRACE_HIP_Y, GrabAnimationTuning.BRACE_FRONT);
    }

    /** The middle of where {@code limb} is torn, what is left of it turned by {@code stump} (held player's model pixels). */
    private static Vector3f joint(Limb limb, Quaternionf stump) {
        return stump.transform(new Vector3f(limb.axisX(false), limb.tearY(), 0.0F)).add(limb.pivot());
    }

    /**
     * The head of a head tear, in the scene: still on, its pull (for the model to pose); torn off, in the
     * tearing hand: placed from where the hand grips it, moved as far as the hand had to be (out of reach,
     * or folded too close), so that the hand is always on it.
     */
    private static void placeHead(GrabScene scene, Tear tear, HeldFrame frame, Vector3f[] handHeld, float now) {
        if (!tear.snapped) {
            scene.headOffset = new Vector3f(tear.headPivot);
            scene.headTurn = new Quaternionf(tear.headTurn);
            scene.headWeight = tear.grip;
            return;
        }
        if (tear.thrown && tear.sinceThrow > GrabAnimationTuning.HEAD_HOLD_WAIT) return;
        Vector3f hand = handHeld[tear.hand.ordinal()];
        Vector3f pivot = new Vector3f(hand).sub(tear.headTurn.transform(new Vector3f(HEAD_GRIP)));
        Vec3 correction = scene.handTarget[tear.hand.ordinal()].subtract(frame.toWorld(hand));
        Vec3 center = frame.toWorld(tear.headTurn.transform(new Vector3f(SeveredLimb.HEAD_CENTER)).add(pivot)).add(correction);
        Quaternionf turn = frame.rotation(new Quaternionf()).mul(FLIP).mul(tear.headTurn).mul(FLIP);
        scene.heldHead = new HeadPlacement(center, turn, frame.scale());
        scene.headGrip = scene.heldHead.toWorld(HEAD_GRIP);
    }

    /**
     * A split, {@code now}: the body set down straight under where it hung ({@code liftedFeet}), standing,
     * its head facing the grabber; both hands go from its ribs to either side of its skull and
     * pull the halves apart as {@link SplitPose} bends them, letting go as they come apart.
     */
    private static GrabScene split(GrabClient.Hold hold, float now, Vec3 grabberFeet, float grabberYaw, float grabberScale, BodyFrame grabberFrame,
                                   float heldScale, float struggleTime, float yaw, Vec3 liftedFeet, float[] tilt) {
        float t = now - hold.splitStart;
        float lower = smooth(t / GrabTuning.SPLIT_LOWER_TICKS);
        float grip = smooth((t - GrabTuning.SPLIT_LOWER_TICKS) / GrabTuning.SPLIT_REACH_TICKS);
        float windupStart = GrabTuning.SPLIT_LOWER_TICKS + GrabTuning.SPLIT_REACH_TICKS;
        float sinceTear = t - GrabTuning.SPLIT_TEAR_TICK;
        SplitTear tear = SplitTear.at(sinceTear);
        float hinge = tear.hinge();
        float u = (hinge - SplitPose.TOP) / (SplitPose.CROTCH - SplitPose.TOP);
        float strain = sinceTear < 0.0F ? 0.0F : tear.strain();
        float squeeze = Mth.sin(Mth.HALF_PI * smooth((t - windupStart) / GrabTuning.SPLIT_WINDUP_TICKS))
                * (1.0F - smooth(Math.max(0.0F, sinceTear) / GrabAnimationTuning.SPLIT_SQUEEZE_TICKS));
        // The halves open as the tear goes down, further while the body holds (shaking), and spring back as it gives.
        float recoil = GrabAnimationTuning.SPLIT_RECOIL * (float) Math.exp(-tear.sinceGive() / GrabAnimationTuning.SPLIT_RECOIL_DAMPING)
                * Mth.sin(Mth.TWO_PI * tear.sinceGive() / GrabAnimationTuning.SPLIT_RECOIL_PERIOD);
        float tremble = GrabAnimationTuning.SPLIT_TREMBLE * strain * wave(now, 2.6F);
        float open = GrabAnimationTuning.SPLIT_TIP * smooth(u / GrabAnimationTuning.SPLIT_TIP_SHARE)
                + GrabAnimationTuning.SPLIT_STRAIN_TIP * strain + recoil + tremble;
        float tip = Math.max(0.0F, Math.min(open, (hinge - SplitPose.TOP) / (2.0F * GrabAnimationTuning.SPLIT_MIN_RADIUS)));
        float apart = Mth.clamp((t - GrabTuning.SPLIT_APART_TICK) / GrabTuning.SPLIT_FALL_TICKS, 0.0F, 1.0F);
        if (apart > 0.0F) tip = Mth.lerp(smooth(apart), tip, GrabAnimationTuning.SPLIT_REST_TIP);
        SplitPose split = new SplitPose(hinge, tip, GrabAnimationTuning.SPLIT_FALL_ANGLE * apart * apart, t >= GrabTuning.SPLIT_LAID_TICK,
                hold.heldId);

        // Straight down from where it hung, onto the grabber's ground: it falls there, not back towards them.
        Vec3 ground = new Vec3(liftedFeet.x, grabberFeet.y, liftedFeet.z);
        Vec3 feet = liftedFeet.lerp(ground, lower);
        float yawToGrabber = GrabGeometry.heldYaw(grabberYaw);
        yaw = Mth.rotLerp(lower, yaw, yawToGrabber);
        float[] settled = {tilt[0] * (1.0F - lower), tilt[1] * (1.0F - lower)};
        float tiltPivot = HeldFrame.heightOf(GrabAnimationTuning.TORSO_GRIP_Y);

        GrabScene draft = new GrabScene(true, new HeldFrame(feet, yaw, heldScale, GoreTuning.JOLT_PIVOT_HEIGHT, new float[2], tiltPivot, settled),
                1.0F, 0.0F, 1.0F);
        float tension = sinceTear > 0.0F && u < 1.0F ? 0.4F + 0.6F * strain : 0.0F;
        float limp = smooth((hinge - GrabAnimationTuning.SPLIT_LIMP_FROM) / GrabAnimationTuning.SPLIT_LIMP_OVER);
        for (Limb limb : Limb.LIMBS) {
            draft.idle(limb, struggleTime, 1.0F + (GrabAnimationTuning.STRUGGLE_IN_TENSION - 1.0F) * tension * (1.0F - limp), settled[1], settled[0], limp);
            // Set down, the legs stand.
            if (!limb.isArm()) draft.rotation[limb.ordinal()].mul(1.0F - lower);
        }

        Vector3f[] handHeld = new Vector3f[LIMBS];
        float letGo = 1.0F - smooth((t - GrabTuning.SPLIT_APART_TICK) / GrabAnimationTuning.SPLIT_LET_GO_TICKS);
        for (Limb arm : new Limb[] {Limb.RIGHT_ARM, Limb.LEFT_ARM}) {
            // The grabber's right hand on the held body's left half.
            float side = arm.isRight() ? 1.0F : -1.0F;
            Vector3f ribs = new Vector3f(side * GrabAnimationTuning.TORSO_GRIP_SIDE, GrabAnimationTuning.TORSO_GRIP_Y, GrabAnimationTuning.TORSO_GRIP_DEPTH);
            float x = side * (GrabAnimationTuning.SPLIT_GRIP_SIDE - GrabAnimationTuning.SPLIT_SQUEEZE * squeeze);
            Vector3f skull = split.place(side, x, GrabAnimationTuning.SPLIT_GRIP_Y, 0.0F, new Vector3f());
            Vector3f hand = new Vector3f(ribs).lerp(skull, grip);
            float arc = GrabAnimationTuning.REACH_ARC * Mth.sin(Mth.PI * grip);
            handHeld[arm.ordinal()] = hand.add(side * arc, -0.5F * arc, -0.5F * arc);
        }

        float armScale = armScale(1.0F);
        HeldFrame frame = new HeldFrame(feet, yaw, heldScale, GoreTuning.JOLT_PIVOT_HEIGHT, new float[2], tiltPivot, settled);

        float kick = tear.sinceGive() < GrabAnimationTuning.CAMERA_SNAP_TICKS && u < 1.0F + 1.0E-3F
                ? GrabAnimationTuning.SPLIT_CAMERA_GIVE * (float) Math.exp(-3.0F * tear.sinceGive() / GrabAnimationTuning.CAMERA_SNAP_TICKS)
                * Mth.sin(Mth.PI * tear.sinceGive() / 2.5F + 0.6F) : 0.0F;
        GrabScene scene = new GrabScene(true, frame, 1.0F, tension * GrabAnimationTuning.CAMERA_TENSION_ROLL * wave(now, 1.3F) + kick, armScale);
        System.arraycopy(draft.posed, 0, scene.posed, 0, LIMBS);
        System.arraycopy(draft.rotation, 0, scene.rotation, 0, LIMBS);
        System.arraycopy(draft.stretch, 0, scene.stretch, 0, LIMBS);
        for (Limb arm : new Limb[] {Limb.RIGHT_ARM, Limb.LEFT_ARM}) {
            Vec3 target = frame.toWorld(handHeld[arm.ordinal()]);
            Vec3 shoulder = grabberFrame.toWorld(arm.pivot());
            double closest = TwoBoneIk.minReach(arm, arm.axisX(false), armScale) * Limb.PIXEL * grabberScale * GrabAnimationTuning.FOLD_MARGIN;
            double farthest = TwoBoneIk.maxReach(arm, arm.axisX(false), armScale) * Limb.PIXEL * grabberScale;
            double distance = target.distanceTo(shoulder);
            if (distance < closest && distance > 1.0E-4) target = shoulder.add(target.subtract(shoulder).scale(closest / distance));
            if (distance > farthest) target = shoulder.add(target.subtract(shoulder).scale(farthest / distance));
            scene.handTarget[arm.ordinal()] = target;
            scene.handWeight[arm.ordinal()] = letGo;
            scene.handModel[arm.ordinal()] = grabberFrame.toModel(target);
        }
        // The head faces the grabber, straight: the cut runs down its middle.
        scene.headOffset = new Vector3f();
        scene.headTurn = new Quaternionf();
        scene.headWeight = lower;
        scene.split = split;
        scene.splitTear = frame.toWorld(new Vector3f(0.0F, Math.min(hinge, SplitPose.CROTCH - 0.5F), -GrabAnimationTuning.SPLIT_TEAR_FRONT));
        return scene;
    }

    /**
     * How far to bring the held body towards the grabber (world) for both hands to be within reach:
     * straight towards the grabber's shoulders, by the least distance that does it for both. A continuous
     * function of the hold, unlike correcting arm by arm: once the arms grow long and the body hangs far
     * out, the corrections are large and a step-by-step fix jumped from one frame to the next.
     */
    private static Vec3 pullIn(HeldFrame frame, BodyFrame grabberFrame, Vector3f[] handHeld, float armScale, float grabberScale) {
        Limb[] arms = {Limb.RIGHT_ARM, Limb.LEFT_ARM};
        Vec3[] shoulders = new Vec3[arms.length];
        Vec3[] targets = new Vec3[arms.length];
        for (int a = 0; a < arms.length; a++) {
            shoulders[a] = grabberFrame.toWorld(arms[a].pivot());
            targets[a] = frame.toWorld(handHeld[arms[a].ordinal()]);
        }
        Vec3 towards = shoulders[0].add(shoulders[1]).subtract(targets[0].add(targets[1])).scale(0.5);
        if (towards.lengthSqr() < 1.0E-8) return Vec3.ZERO;
        Vec3 direction = towards.normalize();
        double pull = 0.0;
        for (int a = 0; a < arms.length; a++) {
            double reach = TwoBoneIk.maxReach(arms[a], arms[a].axisX(false), armScale) * Limb.PIXEL * grabberScale * GrabAnimationTuning.ARM_REACH_SHARE;
            Vec3 fromShoulder = targets[a].subtract(shoulders[a]);
            if (fromShoulder.lengthSqr() <= reach * reach) continue;
            // |fromShoulder + s * direction| = reach, the nearer root; never nearer than the closest it gets on that line.
            double along = fromShoulder.dot(direction);
            double discriminant = along * along - fromShoulder.lengthSqr() + reach * reach;
            pull = Math.max(pull, -along - Math.sqrt(Math.max(0.0, discriminant)));
        }
        return direction.scale(pull);
    }

    /** The torn limb pulled out along its pull, shaking with the tension at {@code time}. */
    private static Quaternionf pulled(Tear tear, float time) {
        float shake = GrabAnimationTuning.SHAKE_DEGREES * tear.tension * Mth.DEG_TO_RAD;
        return new Quaternionf().rotationTo(DOWN, GrabGeometry.pullDirection(tear.limb))
                .rotateLocalX(wave(time, 3.1F) * shake)
                .rotateLocalZ(wave(time, 3.7F) * shake);
    }

    /** Where the tearing hand's end holds {@code limb} turned by {@code rotation} and stretched (model pixels): on its grabber side. */
    private static Vector3f grip(Limb limb, Quaternionf rotation, float stretch) {
        return rotation.transform(new Vector3f(limb.axisX(false), GrabGeometry.gripLength(limb) * stretch, 0.0F))
                .add(limb.pivot()).add(0.0F, 0.0F, -GrabAnimationTuning.LIMB_GRIP_FRONT);
    }

    /**
     * {@code limb} dangling (legs) or thrashing (arms), {@code struggle} times as hard, the legs hanging
     * straight down whatever the body's tilt ({@code pitch} and {@code roll}, degrees); {@code limp} (0 to
     * 1) of the way to a headless body's.
     */
    private void idle(Limb limb, float time, float struggle, float pitch, float roll, float limp) {
        int i = limb.ordinal();
        float side = limb.isRight() ? 1.0F : -1.0F;
        float phase = limb.ordinal() * 0.37F + (limb.isRight() ? 0.0F : 0.5F);
        float x;
        float z;
        // Headless, the arms drop and the legs hang, only twitching.
        float alive = Mth.lerp(limp, 1.0F, GrabAnimationTuning.LIMP_TWITCH);
        if (limb.isArm()) {
            float thrash = GrabAnimationTuning.ARM_THRASH * struggle * alive * Mth.sin(Mth.TWO_PI * (time / GrabAnimationTuning.ARM_THRASH_PERIOD + phase));
            x = Mth.lerp(limp, GrabAnimationTuning.ARM_RAISE, GrabAnimationTuning.ARM_LIMP_RAISE) + thrash;
            z = side * (Mth.lerp(limp, GrabAnimationTuning.ARM_SPREAD, GrabAnimationTuning.ARM_LIMP_SPREAD) + 0.4F * thrash);
        } else {
            float kick = GrabAnimationTuning.LEG_KICK * struggle * alive * Mth.sin(Mth.TWO_PI * (time / GrabAnimationTuning.LEG_KICK_PERIOD + phase));
            x = GrabAnimationTuning.LEG_HANG_PITCH + kick + pitch * GrabAnimationTuning.LEG_SWING_SHARE;
            z = side * GrabAnimationTuning.LEG_SPREAD - roll * GrabAnimationTuning.LEG_SWING_SHARE;
        }
        rotation[i] = new Vector3f(x * Mth.DEG_TO_RAD, 0.0F, z * Mth.DEG_TO_RAD);
        stretch[i] = 1.0F;
        posed[i] = true;
    }

    private static boolean headless(@Nullable LivingEntity held) {
        return held != null && !LimbPresence.isPresent(held, Limb.HEAD);
    }

    /** Which way to turn the held body so that the torn limb's shoulder or hip goes with the pull. */
    private static float twistSign(Limb limb, Vec3 feet, float yaw, float scale) {
        Vec3 pull = GrabGeometry.toWorldDirection(new BodyFrame(feet, yaw, scale), GrabGeometry.pullDirection(limb));
        Vec3 left = new BodyFrame(feet, yaw - 1.0F, scale).toWorld(limb.pivot());
        Vec3 right = new BodyFrame(feet, yaw + 1.0F, scale).toWorld(limb.pivot());
        return right.subtract(left).dot(pull) >= 0 ? 1.0F : -1.0F;
    }

    private static float cameraRoll(Tear tear, float now) {
        float roll = tear.tension * GrabAnimationTuning.CAMERA_TENSION_ROLL * wave(now, 1.3F);
        if (tear.snapped && tear.sinceSnap < GrabAnimationTuning.CAMERA_SNAP_TICKS) {
            float t = tear.sinceSnap;
            roll += GrabAnimationTuning.CAMERA_SNAP_ROLL * (float) Math.exp(-3.0F * t / GrabAnimationTuning.CAMERA_SNAP_TICKS)
                    * Mth.sin(Mth.PI * t / 2.5F + 0.6F);
        } else if (tear.limbTear != null && tear.limbTear.sinceGive() < GrabAnimationTuning.CAMERA_SNAP_TICKS) {
            float t = tear.limbTear.sinceGive();
            roll += GrabAnimationTuning.CAMERA_GIVE_ROLL * (float) Math.exp(-3.0F * t / GrabAnimationTuning.CAMERA_SNAP_TICKS)
                    * Mth.sin(Mth.PI * t / 2.5F);
        }
        return roll;
    }

    /**
     * Where {@code player} faces this frame. Vanilla's {@code getViewYRot} blends the last two ticks'
     * yaws straight, not the short way round: when another player's yaw is set across the wrap (a
     * teleport, a turn past 180), one frame faces the opposite way, and the held body with it.
     */
    public static float viewYaw(Player player, float partialTick) {
        return player == Minecraft.getInstance().player ? player.getViewYRot(partialTick) : Mth.rotLerp(partialTick, player.yRotO, player.getYRot());
    }

    /** How far the first-person body of {@code player} is drawn from their place (zero for anyone else, or in third person). */
    private static Vec3 viewShift(Player player) {
        return player == Minecraft.getInstance().player ? BodyView.shift() : Vec3.ZERO;
    }

    /** Where the renderer puts {@code player}'s feet this frame (from {@code xOld}, which is not always {@code xo}). */
    private static Vec3 drawnFeet(Entity player, float partialTick) {
        return new Vec3(Mth.lerp(partialTick, player.xOld, player.getX()), Mth.lerp(partialTick, player.yOld, player.getY()),
                Mth.lerp(partialTick, player.zOld, player.getZ()));
    }

    /** A smooth wobble between -1 and 1, at {@code rate} times the shake's frequency. */
    private static float wave(float time, float rate) {
        float t = Mth.TWO_PI * GrabAnimationTuning.SHAKE_FREQUENCY * rate * time;
        return 0.6F * Mth.sin(t) + 0.4F * Mth.sin(1.93F * t + 1.1F);
    }

    /** 0 to 1 with no jump in speed at either end. */
    static float smooth(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    private static float square(float x) {
        return x * x;
    }

    private static float easeOut(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - (1.0F - x) * (1.0F - x);
    }

    /** Where a tear is at one moment. */
    private static final class Tear {
        @Nullable
        Limb limb;
        @Nullable
        Limb hand;
        /** How much the limb is gripped and pulled to the tearing pose (0 to 1). */
        float grip;
        /** How far the hand has pulled along the pull (pixels; negative: pushed in). */
        float pull;
        float bodyDrag;
        /** A limb's (not the head's): how it holds and gives. */
        @Nullable
        LimbTear limbTear;
        /** How hard it is pulling (0 to 1), and the body's twist (0 to 1). */
        float tension;
        float twist;
        boolean snapped;
        float sinceSnap;
        /** After the snap: where the hand held the limb when it gave way (model pixels). */
        @Nullable
        Vector3f snapGrip;
        Quaternionf snapRotation = new Quaternionf();
        Quaternionf snapStump = new Quaternionf();
        @Nullable
        Vector3f snapOffset;
        /** Headless, how limp the body has gone (0 to 1). */
        float limp;
        /** A head: its pivot's move along its pull (model pixels), its turn, and after the throw, since when and where the hand gripped it then. */
        final Vector3f headPivot = new Vector3f();
        final Quaternionf headTurn = new Quaternionf();
        boolean thrown;
        float sinceThrow;
        @Nullable
        Vector3f throwGrip;

        static Tear at(GrabClient.Hold hold, BodyKind kind, float now) {
            if (hold.tearing == null) return new Tear();
            if (hold.tearing == Limb.HEAD) return head(hold, now, true);
            if (Float.isNaN(hold.snapAt)) return limb(hold, new LimbTear(hold.tearing, kind, now - hold.tearStart, -1.0F));
            // From the moment it gave way, everything eases back from where it was then: no jump.
            float pulledFor = hold.snapAt - hold.tearStart;
            Tear tear = limb(hold, new LimbTear(hold.tearing, kind, pulledFor, Math.max(0.0F, now - hold.snapAt)));
            LimbTear before = new LimbTear(hold.tearing, kind, pulledFor, -1.0F);
            tear.snapped = true;
            tear.sinceSnap = now - hold.snapAt;
            tear.snapStump = pulled(limb(hold, before), hold.snapAt);
            tear.snapRotation = before.pieceTurn(tear.snapStump);
            tear.snapOffset = new Vector3f(before.offset());
            tear.snapGrip = grip(tear.limb, tear.snapRotation, before.stretch()).add(tear.snapOffset);
            return tear;
        }

        /** An arm's or a leg's tear, as {@code limbTear} has it. */
        private static Tear limb(GrabClient.Hold hold, LimbTear limbTear) {
            Tear tear = new Tear();
            tear.limb = hold.tearing;
            tear.hand = hold.hand;
            tear.limbTear = limbTear;
            tear.grip = limbTear.grip;
            tear.bodyDrag = limbTear.bodyDrag;
            tear.tension = limbTear.tension;
            tear.twist = limbTear.twist;
            return tear;
        }

        /**
         * The head's tear at {@code now} (on this client's clock: the snap is when it heard of it, the throw
         * as long after as on the server), the throw counted only if {@code withThrow}.
         */
        private static Tear head(GrabClient.Hold hold, float now, boolean withThrow) {
            Tear tear = new Tear();
            tear.limb = Limb.HEAD;
            tear.hand = hold.hand;
            float t = now - hold.tearStart;
            int reach = GrabTuning.HEAD_REACH_TICKS;
            int windup = reach + GrabTuning.HEAD_WINDUP_TICKS;
            tear.grip = smooth(t / reach);
            boolean snapped = !Float.isNaN(hold.snapAt) && now >= hold.snapAt;
            // Before it gives, and held at its height should the snap be late.
            float before = snapped ? hold.snapAt - hold.tearStart : t;
            float nod = 0.0F;
            if (before >= windup) {
                float u = Mth.clamp((before - windup) / GrabTuning.HEAD_TENSION_TICKS, 0.0F, 1.0F);
                nod = Mth.lerp(smooth(u), GrabAnimationTuning.HEAD_WINDUP_NOD, -GrabAnimationTuning.HEAD_TILT_BACK);
                tear.tension = smooth(u * 1.4F);
            } else if (before >= reach) {
                nod = GrabAnimationTuning.HEAD_WINDUP_NOD * Mth.sin(Mth.HALF_PI * smooth((before - reach) / GrabTuning.HEAD_WINDUP_TICKS));
            }
            float lift = GrabGeometry.headPull(Math.min(before, GrabTuning.HEAD_SNAP_TICK - 1.0E-3F));
            float drag = Math.max(0.0F, lift) * GrabAnimationTuning.HEAD_BODY_DRAG_SHARE;
            float wobbleX = 0.0F;
            float wobbleZ = 0.0F;
            if (!snapped) {
                tear.pull = lift;
                tear.bodyDrag = drag;
                float shake = GrabAnimationTuning.SHAKE_DEGREES * tear.tension * Mth.DEG_TO_RAD;
                wobbleX = wave(now, 3.1F) * shake;
                wobbleZ = wave(now, 3.7F) * shake;
            } else {
                tear.snapped = true;
                tear.sinceSnap = now - hold.snapAt;
                float x = tear.sinceSnap / GrabTuning.SPINE_PULL_TICKS;
                float settle = smooth(tear.sinceSnap / GrabAnimationTuning.HEAD_SETTLE_TICKS);
                tear.pull = lift + GrabGeometry.spineOut(x);
                tear.tension *= 1.0F - easeOut(tear.sinceSnap / GrabTuning.TEAR_FOLLOW_TICKS);
                float jerk = x < 1.0F ? GrabAnimationTuning.SPINE_JERK * (1.0F - x) * square(Mth.sin(Mth.PI * LimbTuning.SPINE_VERTEBRAE * x)) : 0.0F;
                tear.bodyDrag = drag * (1.0F - settle) + jerk;
                nod *= 1.0F - settle;
                float swing = GrabAnimationTuning.HEAD_WOBBLE * (float) Math.exp(-tear.sinceSnap / GrabAnimationTuning.HEAD_WOBBLE_DAMPING_TICKS);
                wobbleX = swing * Mth.sin(Mth.TWO_PI * tear.sinceSnap / GrabAnimationTuning.HEAD_WOBBLE_PERIOD);
                wobbleZ = 0.6F * swing * Mth.sin(Mth.TWO_PI * tear.sinceSnap / GrabAnimationTuning.HEAD_WOBBLE_PERIOD * 0.7F + 1.3F);
                tear.limp = smooth(tear.sinceSnap / GrabAnimationTuning.LIMP_TICKS);
                float throwAt = hold.snapAt + (GrabTuning.HEAD_THROW_TICK - GrabTuning.HEAD_SNAP_TICK);
                if (withThrow && now > throwAt) {
                    tear.thrown = true;
                    tear.sinceThrow = now - throwAt;
                    tear.throwGrip = head(hold, throwAt, false).headGrip();
                }
            }
            tear.headPivot.set(GrabGeometry.pullDirection(Limb.HEAD)).mul(tear.pull);
            tear.headTurn.rotationX(nod + wobbleX).rotateZ(wobbleZ);
            return tear;
        }

        /** The hand on its way from the ribs to its grip, rising off the body (outwards) on the way. */
        private Vector3f reaching(Vector3f ribs, @Nullable Vector3f limbGrip) {
            if (limbGrip == null) return ribs;
            Vector3f hand = new Vector3f(ribs).lerp(limbGrip, grip);
            float arc = GrabAnimationTuning.REACH_ARC * Mth.sin(Mth.PI * grip);
            return hand.add(Math.signum(limbGrip.x) * arc, -0.5F * arc, -0.5F * arc);
        }

        /** Where the hand grips the head (held player's model pixels). */
        Vector3f headGrip() {
            return headTurn.transform(new Vector3f(HEAD_GRIP)).add(headPivot);
        }

        /** The tearing hand (held player's model pixels): from the ribs to the limb, then on with the pull and back. */
        Vector3f hand(Vector3f ribs, @Nullable Vector3f limbGrip) {
            if (limb == Limb.HEAD) {
                if (!thrown) return reaching(ribs, limbGrip);
                float follow = GrabAnimationTuning.HEAD_FOLLOW_THROUGH * easeOut(sinceThrow / GrabTuning.HEAD_FOLLOW_TICKS);
                Vector3f out = new Vector3f(GrabGeometry.headThrowDirection()).mul(follow).add(throwGrip);
                return out.lerp(ribs, smooth((sinceThrow - GrabTuning.HEAD_FOLLOW_TICKS) / GrabTuning.HEAD_RETURN_TICKS));
            }
            if (!snapped) return reaching(ribs, limbGrip);
            float reach = GrabGeometry.longArms() ? GrabAnimationTuning.FOLLOW_THROUGH : GrabAnimationTuning.SHORT_FOLLOW_THROUGH;
            float follow = reach * easeOut(sinceSnap / GrabTuning.TEAR_FOLLOW_TICKS);
            Vector3f out = new Vector3f(GrabGeometry.pullDirection(limb)).mul(follow).add(snapGrip);
            return out.lerp(ribs, smooth((sinceSnap - GrabTuning.TEAR_FOLLOW_TICKS) / GrabTuning.TEAR_RETURN_TICKS));
        }
    }
}
