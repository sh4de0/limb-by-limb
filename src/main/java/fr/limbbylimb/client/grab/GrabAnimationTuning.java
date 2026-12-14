package fr.limbbylimb.client.grab;

/**
 * How a grab looks ({@link GrabScene}): times in ticks, lengths in model pixels of the held player
 * (y down, z to their back: towards the grabber is -z), angles in degrees. The timing of the tear itself
 * is the server's ({@code grab.GrabTuning}).
 */
final class GrabAnimationTuning {

    // --- Grab and release ---

    /** The held player is lifted from where they stood to the grabber's hands, as the arms reach out for the body. */
    static final float LIFT_TICKS = 5.0F;
    /** Let go: the arms come back to their own motion, the held player's limbs too. */
    static final float RELEASE_TICKS = 6.0F;

    // --- Where the hands hold the body ---

    /** Height of the grip on the held player's ribs (down from the top of the torso). */
    static final float TORSO_GRIP_Y = 7.0F;
    /** The hand's end beside the torso: its half width (4) plus the hand's half thickness (2). */
    static final float TORSO_GRIP_SIDE = 6.0F;
    /** Fingers wrapping a little past the middle of the torso's depth. */
    static final float TORSO_GRIP_DEPTH = 0.6F;
    /** On a gripped limb, the hand's end sits this much on the grabber's side of its axis. */
    static final float LIMB_GRIP_FRONT = 1.2F;
    /** The hand moving to the limb rises off the body on its way (outwards). */
    static final float REACH_ARC = 2.5F;
    /** The grabber's arm stops short of straight: targets further than this share of its length pull the held body closer. */
    static final float ARM_REACH_SHARE = 0.96F;
    /** Nor closer to the shoulder than its fullest fold, with this margin. */
    static final float FOLD_MARGIN = 1.1F;

    // --- Dangling and struggling ---

    /** Legs hang a little forwards and apart, kicking. */
    static final float LEG_HANG_PITCH = -8.0F;
    static final float LEG_SPREAD = 6.0F;
    static final float LEG_KICK = 22.0F;
    static final float LEG_KICK_PERIOD = 13.0F;
    /** Arms flung up and out to the sides (clear of the grabber's head and hands), thrashing. */
    static final float ARM_RAISE = -35.0F;
    static final float ARM_SPREAD = 105.0F;
    static final float ARM_THRASH = 20.0F;
    static final float ARM_THRASH_PERIOD = 9.0F;
    /** The struggle grows this much while a limb is pulled. */
    static final float STRUGGLE_IN_TENSION = 1.8F;

    // --- Swinging with the grabber ---

    /** The body swings like a pendulum held at the ribs: its tilt per block/tick of the grabber's change of speed. */
    static final float SWING_GAIN = 70.0F;
    static final float SWING_STIFFNESS = 0.18F;
    static final float SWING_DAMPING = 0.22F;
    static final float SWING_MAX = 14.0F;
    /** The legs swing behind the body's tilt (share of the tilt). */
    static final float LEG_SWING_SHARE = 0.8F;

    // --- Tearing ---

    /** Anticipation: the hand pushes the limb in (pixels along the pull, negative: into the body). */
    static final float WINDUP_PUSH = -1.4F;
    /** At the snap, how far the hand has pulled the limb out (pixels along the pull). */
    static final float TENSION_PULL = 3.4F;
    /** Of the pull, the share that drags the body along; the rest stretches the limb. */
    static final float BODY_DRAG_SHARE = 0.45F;
    /** The body turns its torn side towards the pull, and leans. */
    static final float TENSION_TWIST = 14.0F;
    static final float TENSION_LEAN = 7.0F;
    /** Shaking at the height of the tension (pixels, degrees) and how fast (cycles per tick). */
    static final float SHAKE_PIXELS = 0.35F;
    static final float SHAKE_DEGREES = 2.2F;
    static final float SHAKE_FREQUENCY = 0.62F;
    /** After the snap the hand carries on this far along the pull, then comes back. */
    static final float FOLLOW_THROUGH = 5.0F;
    /** If the limb has not gone this long after its snap was due, the tear is over all the same. */
    static final float SNAP_WAIT_TICKS = 20.0F;

    // --- Tearing the head off ---

    /** Where the tearing hand's end grips the head (the head's own pixels, the neck at 0): on top of it. */
    static final float HEAD_GRIP_Y = -8.8F;
    static final float HEAD_GRIP_Z = 0.0F;
    /** The head nods forwards as it is pushed down, tips back as it is pulled up (radians). */
    static final float HEAD_WINDUP_NOD = 0.15F;
    static final float HEAD_TILT_BACK = 0.45F;
    /** The body hangs from the head: this share of the head's lift drags it up too. */
    static final float HEAD_BODY_DRAG_SHARE = 0.4F;
    /** Once off, the head comes back upright over this long, wobbling on the spine (radians, a damped swing). */
    static final float HEAD_SETTLE_TICKS = 5.0F;
    static final float HEAD_WOBBLE = 0.2F;
    static final float HEAD_WOBBLE_PERIOD = 7.0F;
    static final float HEAD_WOBBLE_DAMPING_TICKS = 8.0F;
    /** Each vertebra coming out jerks the body (pixels). */
    static final float SPINE_JERK = 0.45F;
    /** The throw: the hand carries on this far the throw's way (pixels). */
    static final float HEAD_FOLLOW_THROUGH = 4.0F;
    /** After the throw, the hand still shows the head this long if the thrown one has not shown up yet. */
    static final float HEAD_HOLD_WAIT = 20.0F;
    /** Headless, the body goes limp over this long: the arms drop, only twitching (share of the struggle left). */
    static final float LIMP_TICKS = 6.0F;
    static final float ARM_LIMP_RAISE = -6.0F;
    static final float ARM_LIMP_SPREAD = 14.0F;
    static final float LIMP_TWITCH = 0.35F;

    // --- Camera ---

    /** The view shakes this much (degrees of roll) while pulling, kicks at the snap and settles. */
    static final float CAMERA_TENSION_ROLL = 0.35F;
    static final float CAMERA_SNAP_ROLL = 1.6F;
    static final float CAMERA_SNAP_TICKS = 8.0F;

    private GrabAnimationTuning() {}
}
