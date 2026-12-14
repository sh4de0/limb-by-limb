package fr.limbbylimb.grab;

import fr.limbbylimb.limb.BodyFrame;
import fr.limbbylimb.limb.Limb;
import fr.limbbylimb.limb.LimbTuning;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Where a held player is and which way a limb is torn, the same on the server (which places the held
 * player, picks the hand and throws the torn limb) and on the clients (which draw it): the held player
 * faces the grabber, lifted in front of them at their hands' height. Model directions are in the held
 * player's model space ({@link Limb}: x to their left, y down, z to their back), so towards the grabber
 * is -z.
 */
public final class GrabGeometry {

    private static final Vector3fc RIGHT_ARM_PULL = new Vector3f(-1.0F, -0.1F, -0.55F).normalize();
    private static final Vector3fc LEFT_ARM_PULL = new Vector3f(1.0F, -0.1F, -0.55F).normalize();
    private static final Vector3fc RIGHT_LEG_PULL = new Vector3f(-0.6F, 0.75F, -0.45F).normalize();
    private static final Vector3fc LEFT_LEG_PULL = new Vector3f(0.6F, 0.75F, -0.45F).normalize();
    /** The head goes up out of the neck, hardly towards the grabber (it would come into their face). */
    private static final Vector3fc HEAD_PULL = new Vector3f(0.0F, -1.0F, -0.12F).normalize();
    /** The thrown head goes off to the grabber's right (the held player's left), up and a little towards the grabber. */
    private static final Vector3fc HEAD_THROW = new Vector3f(0.75F, -0.55F, -0.35F).normalize();

    private static volatile boolean longArms = true;

    private GrabGeometry() {}

    /**
     * Whether grabbers' arms grow long and hold the player further away (the server's setting
     * {@code grab_long_arms}, which the server sets here and sends its clients with each grab).
     */
    public static boolean longArms() {
        return longArms;
    }

    public static void setLongArms(boolean on) {
        longArms = on;
    }

    /** The held player's feet for a grabber whose feet are at {@code grabberFeet}, facing {@code grabberYaw}. */
    public static Vec3 heldFeet(Vec3 grabberFeet, float grabberYaw, float scale) {
        double yaw = Math.toRadians(grabberYaw);
        double forward = (longArms ? GrabTuning.LONG_ARMS_HOLD_FORWARD : GrabTuning.HOLD_FORWARD) * scale;
        double height = (longArms ? GrabTuning.LONG_ARMS_HOLD_HEIGHT : GrabTuning.HOLD_HEIGHT) * scale;
        return grabberFeet.add(-Math.sin(yaw) * forward, height, Math.cos(yaw) * forward);
    }

    //? if <1.20.5 {
    /*/^*
     * Part of its base jump {@code player} keeps: less while holding someone, who rides them (see
     * {@code mixin.EntityMixin}). Since 1.20.5 {@code server.Grabs} modifies the jump strength attribute instead.
     ^/
    public static float jumpFactor(net.minecraft.world.entity.player.Player player) {
        for (net.minecraft.world.entity.Entity passenger : player.getPassengers()) {
            if (fr.limbbylimb.limb.LimbBodies.canLoseLimbs(passenger)) return (float) GrabTuning.HOLDING_JUMP;
        }
        return 1.0F;
    }
    *///?}

    /** The held player's body faces the grabber. */
    public static float heldYaw(float grabberYaw) {
        return grabberYaw + 180.0F;
    }

    /** The direction {@code limb} is pulled to be torn off: out from the body and towards the grabber (model space, unit). */
    public static Vector3fc pullDirection(Limb limb) {
        return switch (limb) {
            case RIGHT_ARM -> RIGHT_ARM_PULL;
            case LEFT_ARM -> LEFT_ARM_PULL;
            case RIGHT_LEG -> RIGHT_LEG_PULL;
            case LEFT_LEG -> LEFT_LEG_PULL;
            case HEAD -> HEAD_PULL;
        };
    }

    /** The direction the grabber throws a torn-off head (model space, unit). */
    public static Vector3fc headThrowDirection() {
        return HEAD_THROW;
    }

    /**
     * How far the head being torn off has moved along its pull ({@link #pullDirection}), {@code ticks}
     * into the tear on the server's timeline (model pixels, negative: pushed down): pushed in, lifted while
     * the neck stretches, then, past the snap, out as the spine comes after it, in jerks, one per vertebra.
     * The server throws the head from there; the clients start from it and add the shaking.
     */
    public static float headPull(float ticks) {
        int windup = GrabTuning.HEAD_REACH_TICKS + GrabTuning.HEAD_WINDUP_TICKS;
        if (ticks < GrabTuning.HEAD_REACH_TICKS) return 0.0F;
        if (ticks < windup) {
            float x = smooth((ticks - GrabTuning.HEAD_REACH_TICKS) / GrabTuning.HEAD_WINDUP_TICKS);
            return -GrabTuning.HEAD_WINDUP_PUSH * (float) Math.sin(Math.PI / 2 * x);
        }
        if (ticks < GrabTuning.HEAD_SNAP_TICK) {
            float u = Math.min(1.0F, (ticks - windup) / GrabTuning.HEAD_TENSION_TICKS);
            return -GrabTuning.HEAD_WINDUP_PUSH + (GrabTuning.HEAD_TENSION_LIFT + GrabTuning.HEAD_WINDUP_PUSH) * u * u;
        }
        return GrabTuning.HEAD_TENSION_LIFT + spineOut((ticks - GrabTuning.HEAD_SNAP_TICK) / GrabTuning.SPINE_PULL_TICKS);
    }

    /**
     * How far the head has gone past the snap, {@code x} (0 to 1) through the spine's pull (model pixels):
     * fast at first, slower as more of the spine is out, catching once per vertebra (never going back).
     */
    public static float spineOut(float x) {
        float t = Math.min(1.0F, Math.max(0.0F, x));
        float eased = 1.0F - (1.0F - t) * (1.0F - t);
        int vertebrae = LimbTuning.SPINE_VERTEBRAE;
        float jerks = eased - 0.7F * (float) Math.sin(2.0 * Math.PI * vertebrae * eased) / (2.0F * (float) Math.PI * vertebrae);
        return (vertebrae * LimbTuning.SPINE_PITCH + GrabTuning.SPINE_SLACK) * jerks;
    }

    private static float smooth(float t) {
        float x = Math.min(1.0F, Math.max(0.0F, t));
        return x * x * (3.0F - 2.0F * x);
    }

    /** Where the tearing hand grips {@code limb}, down from its pivot (model pixels): the forearm, just above the knee, or (up) the head. */
    public static float gripLength(Limb limb) {
        return limb.isHead() ? 6.0F : limb.isArm() ? 8.0F : 5.0F;
    }

    /** The grabber's hand ({@link Limb#RIGHT_ARM} or {@link Limb#LEFT_ARM}) nearest to where {@code limb} of the held player is gripped. */
    public static Limb nearestHand(BodyFrame grabber, BodyFrame held, Limb limb) {
        Vec3 grip = held.toWorld(new Vector3f(pullDirection(limb)).mul(gripLength(limb)).add(limb.pivot()));
        double right = grabber.toWorld(Limb.RIGHT_ARM.pivot()).distanceToSqr(grip);
        double left = grabber.toWorld(Limb.LEFT_ARM.pivot()).distanceToSqr(grip);
        return right <= left ? Limb.RIGHT_ARM : Limb.LEFT_ARM;
    }

    /** {@code direction} (model space) turned into the world by {@code frame}. */
    public static Vec3 toWorldDirection(BodyFrame frame, Vector3fc direction) {
        return frame.toWorld(direction).subtract(frame.toWorld(new Vector3f()));
    }
}
