package fr.limbbylimb.client.corpse;

/** How a headless body falls and lies (client): times in ticks, angles in radians, sizes in model pixels. */
final class CorpseTuning {

    /** From standing (or hanging) to lying, faster and faster: how long, and how late the speed comes. */
    static final float FALL_TICKS = 15.0F;
    static final float FALL_EASE = 2.3F;
    /** The body bounces off the ground once: this share of the way back up, for this long. */
    static final float REBOUND = 0.035F;
    static final float REBOUND_TICKS = 5.0F;
    /** The limbs reach the ground this much after the body, thrown up on the way. */
    static final float LIMB_LAG_TICKS = 5.0F;
    static final float ARM_FLING = 1.15F;
    static final float LEG_FLING = 0.3F;

    /** How far from the torso the limbs lie, each at random between the two; an arm now and then above the shoulder. */
    static final float ARM_SPREAD_MIN = 0.2F;
    static final float ARM_SPREAD_MAX = 1.2F;
    static final float ARM_ABOVE_CHANCE = 0.2F;
    static final float ARM_ABOVE_MIN = 1.9F;
    static final float ARM_ABOVE_MAX = 2.5F;
    static final float LEG_SPREAD_MIN = 0.03F;
    static final float LEG_SPREAD_MAX = 0.32F;

    /** How often a body falls on its face, when nothing pushes it back. */
    static final float FACE_DOWN_CHANCE = 0.4F;
    /** It turns as it falls to find room, in steps of this many degrees, up to half a turn. */
    static final int TURN_STEP = 30;
    static final float TURN_AT_RANDOM = 18.0F;

    /** Its lowest point sits this far above the ground, outer clothes and armour under it: not in the plane of the ground's top. */
    static final float GROUND_GAP = 0.5F;
    static final float ARMOUR_THICKNESS = 1.3F;

    /**
     * How far each limb lies above the plane of the torso (in the order of {@code Limb.LIMBS}): lying flat, a limb
     * turned into the torso or another limb would have its faces in the same plane as theirs. No two of these differ
     * by as much as two of what they are drawn with do (sleeves 0.25, leggings 0.4 and 0.5, boots 0.9, chestplate 1).
     */
    static final float[] LIMB_LIFTS = {0.08F, 0.4F, 0.04F, 0.37F};
    /** Bodies lying across each other are not at the same height either: one of so many, this far apart. */
    static final int BODY_LIFTS = 8;
    static final float BODY_LIFT_STEP = 0.05F;

    /** What is under it: this far across (half, blocks at a player's size), this thick, at these shares of its length. */
    static final double FOOTPRINT_HALF = 0.17;
    static final double FOOTPRINT_HEIGHT = 0.2;
    static final double[] FOOTPRINTS = {0.3, 0.62, 0.95};
    /** How far down the ground is looked for, and how far into it a body may start (blocks). */
    static final double GROUND_SEARCH = 4.0;
    static final double GROUND_RISE = 0.6;

    /** At most this many bodies are kept: beyond, the oldest sink away. */
    static final int MAX_CORPSES = 48;
    /** Where a body was last drawn holds for this long (ticks). */
    static final long LAST_DRAWN_TICKS = 4L;

    private CorpseTuning() {}
}
