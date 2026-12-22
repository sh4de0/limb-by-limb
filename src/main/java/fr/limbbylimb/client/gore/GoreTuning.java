package fr.limbbylimb.client.gore;

/**
 * Every setting of what a client shows when a limb or the head is torn off ({@link TearEffects}, {@link Blood},
 * {@link TornMesh}; the spine's own are in {@link SpineTuning}). Distances in blocks, speeds in blocks per tick, times in ticks unless named
 * otherwise; geometry of the torn ends in model pixels.
 */
public final class GoreTuning {

    private GoreTuning() {}

    // --- The torn end (TornMesh, model pixels) ---

    /** Texels of the gore texture per model pixel: twice the skin's, a little finer than the body. */
    public static final float GORE_TEXELS_PER_PIXEL = 2.0F;
    /** How far the skin's torn edge strays from the tear's height, up or down. */
    public static final float SKIN_JAG = 1.0F;
    /** Flaps of skin hanging past the edge: how many, and how far past. */
    public static final int SKIN_FLAPS = 2;
    public static final float FLAP_MIN = 1.0F;
    public static final float FLAP_MAX = 2.0F;
    /** Band of raw, bloody skin along the torn edge. */
    public static final float WOUND_EDGE = 0.5F;
    /** How far the cloth's edge strays from the skin's (it tears elsewhere). */
    public static final float SLEEVE_JAG = 1.25F;
    /** Flesh bulges past the skin's edge by up to this much... */
    public static final float FLESH_BULGE = 1.0F;
    /** ...and its bundles (a few, a pixel across) even further. */
    public static final int MUSCLE_BUNDLES = 3;
    public static final float BUNDLE_EXTRA = 0.75F;
    /** The bone: its side (an arm's is thinner), and how far it sticks out past the skin's edge. */
    public static final float BONE_SIDE_ARM = 1.0F;
    public static final float BONE_SIDE_LEG = 1.5F;
    public static final float BONE_OUT_MIN = 1.75F;
    public static final float BONE_OUT_MAX = 2.5F;
    /** Strands of sinew hanging out, and how far past the flesh. */
    public static final int SINEWS = 2;
    public static final float SINEW_OUT_MIN = 0.75F;
    public static final float SINEW_OUT_MAX = 1.75F;
    /** Lumps of flesh stuck on the edge, overhanging it. */
    public static final int CHUNKS = 3;
    public static final float CHUNK_MIN = 0.75F;
    public static final float CHUNK_MAX = 1.25F;

    // --- The torn neck (TornMesh, model pixels) ---

    /** The neck: 4 pixels across, in the middle of the torso's top. */
    public static final float NECK_WIDTH = 4.0F;
    /** How high the collar of neck left on the torso stands (its ragged edge strays half as much as a limb's). */
    public static final float NECK_STUMP = 1.5F;
    public static final float NECK_JAG = 0.5F;
    /** The hole the spine left in the collar has its floor this high: above the torso's outer layer, which would hide it. */
    public static final float NECK_HOLE_FLOOR = 0.35F;
    /** Under a torn-off head, the neck starts this far inside the head, and the spine's socket is this deep. */
    public static final float NECK_INSIDE = 0.5F;
    public static final float NECK_SOCKET = 0.5F;
    /** A neck stretched by a pull further than this (model pixels) splits red around its middle. */
    public static final float NECK_SPLIT_LIFT = 0.8F;

    // --- The stump on the body (mc26.Stumps, model pixels) ---

    /** Share of the missing limb's swing a stump still follows. */
    public static final float STUMP_SWING = 0.25F;
    /** Blood run down the torso under a torn arm: off the skin by, wide, long. */
    public static final float RUN_LIFT = 0.3F;
    public static final float RUN_WIDTH = 3.5F;
    public static final float RUN_LENGTH = 6.5F;

    // --- The tear (TearEffects) ---

    /** Drops in the first burst, and their speed out of the wound. */
    public static final int BURST_DROPS = 70;
    public static final double BURST_SPEED_MIN = 0.12;
    public static final double BURST_SPEED_MAX = 0.42;
    /** Spread of the burst around its direction (radians). */
    public static final double BURST_CONE = 0.9;
    /** Bits of flesh in the burst, which stay where they land. */
    public static final int BURST_BITS = 5;
    /** A bone or a stick that breaks instead: shards out of the break, their speed along its way, and their spread. */
    public static final int SHARDS = 14;
    public static final double SHARD_SPEED = 0.12;
    public static final double SHARD_SPREAD = 0.18;
    /** The body's jolt: lean away from the wound, then sway back (degrees, a damped swing). */
    public static final float JOLT_ROLL_DEGREES = 16.0F;
    public static final float JOLT_PITCH_DEGREES = 7.0F;
    public static final float JOLT_DAMPING_TICKS = 4.0F;
    public static final float JOLT_PERIOD_TICKS = 9.0F;
    public static final int JOLT_TICKS = 16;
    /** Height of the body's pivot for the jolt: the hips (blocks). */
    public static final float JOLT_PIVOT_HEIGHT = 0.7F;

    // --- Bleeding afterwards (Blood) ---

    /** Spurts with each heartbeat, weaker each time, for this long. */
    public static final int SPURT_TICKS = 70;
    public static final int HEARTBEAT_TICKS = 11;
    public static final int SPURT_DROPS = 12;
    public static final double SPURT_SPEED = 0.22;
    /** Then dripping, slower and slower, until this long after the tear. */
    public static final int DRIP_TICKS = 200;
    /** Chance of a drop per tick when dripping starts. */
    public static final float DRIP_CHANCE = 0.5F;
    /** A torn-off limb leaves a trail while it moves, during this long after it was thrown. */
    public static final int TRAIL_TICKS = 120;
    public static final float TRAIL_CHANCE = 0.6F;

    // --- Drops and splatters (Blood) ---

    public static final double DROP_GRAVITY = 0.045;
    public static final double DROP_DRAG = 0.985;
    /** A drop's size (blocks, a cube). */
    public static final float DROP_MIN = 0.018F;
    public static final float DROP_MAX = 0.036F;
    /** A drop still flying after this long is dropped. */
    public static final int DROP_LIFE = 160;
    /** The splatter a drop leaves is this many times its size, a little more the faster it lands. */
    public static final float SPLAT_SCALE = 7.0F;
    public static final float SPLAT_SPEED_SCALE = 6.0F;
    public static final float SPLAT_MAX = 0.6F;
    /** How long splatters and bits of flesh stay, then how long they take to fade, seconds. */
    public static final int SPLAT_SECONDS = 40;
    public static final int SPLAT_FADE_SECONDS = 8;
    /** Bits of flesh bounce this much off what they hit. */
    public static final double BIT_BOUNCE = 0.3;
    /** At most this many drops flying and splatters lying: the oldest go first. */
    public static final int MAX_DROPS = 900;
    public static final int MAX_SPLATTERS = 500;
    /** Splatters are only made, and drawn, this close to the camera (blocks). */
    public static final double DRAW_DISTANCE = 64.0;

    /**
     * How often blood on blocks checks the block is still there (ticks), and how far off its face a
     * splatter (or a bit) is when it falls off one that went (blocks).
     */
    public static final int SUPPORT_CHECK_TICKS = 4;
    public static final double FALLEN_OFF = 0.02;

    // --- A body split in half, on the ground ---

    /** How long its halves lie there (ticks), sinking into the ground at the end, how long and how deep (blocks). */
    public static final int SPLIT_REMAINS_TICKS = 1200;
    public static final float SPLIT_SINK_TICKS = 40.0F;
    public static final float SPLIT_SINK_DEPTH = 0.45F;
    /** They settle onto the ground over this long. */
    public static final float SPLIT_SETTLE_TICKS = 4.0F;
    /** Blood spreads under each: a new patch this often, for this long (ticks), this big, this far around the cut at the end (blocks). */
    public static final int SPLIT_POOL_EVERY = 7;
    public static final int SPLIT_POOL_TICKS = 130;
    public static final float SPLIT_POOL_MIN = 0.3F;
    public static final float SPLIT_POOL_MAX = 0.6F;
    public static final float SPLIT_POOL_REACH = 0.42F;
}
