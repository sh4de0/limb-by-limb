package fr.limbbylimb.limb;

/**
 * Settings of the torn-off limb or head, the same on the server and the clients ({@link SeveredLimb}), and
 * of the spine a torn-off head pulls out with it. Speeds in blocks per tick, angles in radians, sizes in
 * model pixels; how long it lies there is the server's setting ({@code server.ServerConfig}).
 */
public final class LimbTuning {

    private LimbTuning() {}

    /** How far down a torso its waist is, where a dead body folds (share of its height). */
    public static final float WAIST = 7.0F / 12.0F;

    // --- Thrown off the body ---

    /** Away from the body, from the shoulder or hip it was torn from. */
    public static final double THROW_SPEED = 0.2;
    /** Upwards, so that it flies a little before falling. */
    public static final double THROW_UP = 0.2;
    /** Random part added to each axis (plus or minus). */
    public static final double THROW_SPREAD = 0.05;
    /** Share of the player's own motion the limb keeps. */
    public static final double CARRIED_MOTION = 0.8;

    // --- Flight and landing ---

    public static final double GRAVITY = 0.04;
    public static final double AIR_DRAG = 0.98;
    /** Horizontal speed kept per tick on the ground. */
    public static final double GROUND_FRICTION = 0.62;
    /** Share of the falling speed sent back up when it lands. */
    public static final double BOUNCE = 0.38;
    /** Below this falling speed it stays down instead of bouncing. */
    public static final double MIN_BOUNCE_SPEED = 0.09;
    /** Share of the speed sent back off a wall it hits. */
    public static final double WALL_BOUNCE = 0.3;

    /** A server's correction of where it is closes this much per tick on a client (share kept). */
    public static final double CORRECTION_KEPT = 0.55;

    // --- Tumbling (drawn only, each client on its own) ---

    /** Spin while flying, radians per tick. */
    public static final float MIN_SPIN = 0.3F;
    public static final float MAX_SPIN = 0.6F;
    /** Spin kept per tick once it touches the ground. */
    public static final float GROUND_SPIN_KEPT = 0.55F;
    /** On the ground, how strongly it is pulled over onto a side (per tick, per radian left), and the spin it keeps. */
    public static final float SETTLE_PULL = 0.16F;
    public static final float SETTLE_DAMPING = 0.62F;
    /** How far below it the ground is looked for (blocks): further, it turns freely. */
    public static final float GROUND_PROBE = 1.0F;
    /** Limp: how far an elbow or a knee is bent at rest (radians), a bare bone's share of it, and at most. */
    public static final float MIN_LIMP = 0.35F;
    public static final float MAX_LIMP = 0.95F;
    public static final float BONE_LIMP = 0.6F;
    public static final float LIMP_LIMIT = 1.4F;
    /** How it gives: pulled to rest (per tick, per radian left), kicked by a landing (radians per block per tick), the speed kept. */
    public static final float LIMP_PULL = 0.14F;
    public static final float LIMP_IMPACT = 1.2F;
    public static final float LIMP_DAMPING = 0.72F;
    /** How fast what hangs from it follows its motion (share per tick). */
    public static final double DRIFT_FOLLOW = 0.4;

    // --- A head: thrown off the body by the limb command (pulled off by a grabber, see grab.GrabTuning) ---

    /** Up out of the neck, faster than a limb: the spine whips out after it. */
    public static final double HEAD_THROW_UP = 0.38;
    /** Sideways, a random direction. */
    public static final double HEAD_THROW_SIDE = 0.12;

    // --- The spine that comes out with the head ---

    /** Vertebrae from the skull down to the pelvis, and the distance from one to the next. */
    public static final int SPINE_VERTEBRAE = 12;
    public static final float SPINE_PITCH = 1.15F;
    /** The spine runs this far towards the back from the middle of the neck and torso. */
    public static final float SPINE_DEPTH = 0.5F;

    // --- Going away ---

    /** Ticks it takes to sink into the ground at the end of its time. */
    public static final int SINK_TICKS = 60;
    /** Ticks over which it loses its colour before the end. */
    public static final float DECAY_TICKS = 300.0F;
    /** How deep it sinks, blocks (deeper than it is thick). */
    public static final float SINK_DEPTH = 0.3F;
}
