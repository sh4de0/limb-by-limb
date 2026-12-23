package fr.limbbylimb.client.corpse;

import fr.limbbylimb.client.gore.GoreTuning;
import fr.limbbylimb.limb.BodyKind;
import fr.limbbylimb.limb.Limb;
import fr.limbbylimb.limb.LimbBodies;
import fr.limbbylimb.ragdoll.Pusher;
import fr.limbbylimb.ragdoll.Ragdoll;
import fr.limbbylimb.ragdoll.RigidBox;
import fr.limbbylimb.ragdoll.level.LevelWorld;
import fr.limbbylimb.ragdoll.level.Pushers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * A body dead of losing its head, on this client: from how it was last drawn ({@link BodyPose}) and the speed it had, it
 * collapses, limp, over whatever is there ({@link CorpseRagdoll}), and lies until it sinks. It keeps what the server forgets
 * with the entity: the limbs it had, its armour. {@link #pose} is the one place that says where the body and
 * each of its parts are; the renderers draw what it returns ({@link DrawnBody}), the blood runs from there.
 */
public final class Corpse {

    /** What a corpse keeps wearing (the helmet went with the head). */
    static final EquipmentSlot[] ARMOUR = {EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** The soles in the model (pixels, y down), and from the middle of a torso lying down to the ground. */
    private static final float SOLES = 24.0F;
    private static final double LYING = 2.6;

    /** The entity that died, and what is drawn of it: itself, or for the local player, a stand-in ({@link Corpses}). */
    final LivingEntity dead;
    final LivingEntity body;
    private final Set<Limb> missing;
    private final ItemStack[] armour;
    private final float born;
    private final BodyPose start;
    private final CorpseRagdoll boxes;
    private final Ragdoll ragdoll;
    /** Blocks a model pixel is, and the entity's own scale. */
    private final float pixel;
    private final float scale;
    private final double startHeight;
    /** How many ticks its ragdoll has lived, the first one cut short. */
    private int lived;
    /** Which of its sides is up, towards its back (1) or its front (-1): its limbs are drawn a little that way. */
    private float upSide;
    private int thudAt = -CorpseTuning.THUD_EVERY;
    /** When it starts to sink into the ground (the corpses' clock). */
    private float sinksAt;
    private final BodyPose drawn = new BodyPose();
    private float drawnAt = Float.NaN;
    /** For the automatic test: how many times it was drawn this frame, and the one before. */
    int draws;
    int drawsBefore;

    /** {@code before}: how it was drawn a little before {@code start}, null if that is not known. */
    Corpse(ClientLevel level, LivingEntity dead, LivingEntity body, Set<Limb> missing, ItemStack[] armour, BodyPose start, @Nullable BodyPose before,
           boolean held, int earlier, float now) {
        this.dead = dead;
        this.body = body;
        this.missing = missing.isEmpty() ? EnumSet.noneOf(Limb.class) : EnumSet.copyOf(missing);
        this.armour = armour;
        this.start = start;
        this.born = now;
        this.sinksAt = now + GoreTuning.SPLIT_REMAINS_TICKS - GoreTuning.SPLIT_SINK_TICKS;
        this.pixel = Limb.PIXEL * LimbBodies.frameScale(dead);
        this.scale = ownScale(dead);
        BodyMeasures measures = start.measures == null ? BodyMeasures.player() : start.measures;
        // The same on every client, and not the same again for a player who dies where they did.
        long seed = dead.getUUID().getLeastSignificantBits() * 31L + earlier * 101L;
        this.boxes = new CorpseRagdoll(measures, pixel, start.stance(measures, scale), before == null ? null : before.stance(measures, scale),
                before == null ? 0.0 : start.time - before.time, this::isPresent, gaps(earlier), held, isStiff(dead), LimbBodies.build(dead).density(), seed);
        this.ragdoll = boxes.ragdoll;
        this.startHeight = place(1.0).y;
        this.upSide = back().y < 0.0F ? -1.0F : 1.0F;
        // The rest of the tick it died in.
        advance(level, List.of(), Math.max(0.05, 1.0 - Mth.frac(now)));
    }

    static boolean isStiff(LivingEntity dead) {
        BodyKind kind = LimbBodies.kind(dead);
        return kind != null && !kind.bends();
    }

    private static float ownScale(LivingEntity entity) {
        //? if >=1.20.5 {
        return entity.getScale();
        //?} else {
        /*return 1.0F;
        *///?}
    }

    /** How far from the ground the torso, then each limb, stays (model pixels): what is worn on it lies in between. */
    private double[] gaps(int earlier) {
        double lift = Math.floorMod(dead.getId() + earlier, CorpseTuning.BODY_LIFTS) * CorpseTuning.BODY_LIFT_STEP;
        boolean chest = !armour[0].isEmpty();
        boolean legs = !armour[1].isEmpty() || !armour[2].isEmpty();
        double[] gaps = new double[1 + Limb.LIMBS.size()];
        gaps[0] = gap(chest || legs) + lift;
        for (Limb limb : Limb.LIMBS) gaps[1 + limb.ordinal()] = gap(limb.isArm() ? chest : legs) + lift;
        return gaps;
    }

    private static double gap(boolean covered) {
        return covered ? CorpseTuning.ARMOUR_THICKNESS : CorpseTuning.GROUND_GAP;
    }

    public boolean isPresent(Limb limb) {
        return !missing.contains(limb);
    }

    // --- Moving ---

    /** One tick. Returns the speed it hits the ground at, 0 if it does not, or has just done. */
    double tick(ClientLevel level) {
        // The tick it died in was done then.
        if ((int) Corpses.now(0.0F) == (int) born) return 0.0;
        // Sinking, it goes through what held it: it is not to fall any more.
        if (isSinking()) return 0.0;
        advance(level, Pushers.in(level, box(1.0F).inflate(1.0)), 1.0);
        if (ragdoll.impact() < CorpseTuning.THUD_SPEED || lived - thudAt < CorpseTuning.THUD_EVERY) return 0.0;
        thudAt = lived;
        return ragdoll.impact();
    }

    private void advance(ClientLevel level, List<Pusher> pushers, double ticks) {
        boxes.giveWay();
        ragdoll.advance(new LevelWorld(level), pushers, ticks);
        lived++;
        float back = back().y;
        if (Math.abs(back) > 0.3F) upSide = Mth.approach(upSide, Math.signum(back), 0.1F);
    }

    /** Which way its back is. */
    private Vector3f back() {
        return boxes.chest.turn(1.0, new Quaternionf()).transform(new Vector3f(0.0F, 0.0F, 1.0F));
    }

    // --- Where it is ---

    /** How far through the ragdoll's last tick {@code now} is (0 to 1). */
    private double partial(float now) {
        int tick = (int) now;
        if (tick != (int) born) return isSinking() ? 1.0 : now - tick;
        return Mth.clamp((now - born) / (tick + 1.0F - born), 0.0F, 1.0F);
    }

    /** Where the body and each of its parts are at {@code partialTick}. The same object from one call to the next. */
    BodyPose pose(float partialTick) {
        float now = Corpses.now(partialTick);
        if (now == drawnAt) return drawn;
        drawnAt = now;
        double partial = partial(now);
        float settled = (float) Math.min(1.0, (lived - 1 + partial) / CorpseTuning.SETTLE_TICKS);
        float loose = 1.0F - settled;

        Vector3d feet = boxes.feet(partial, drawn.turn);
        feet.y -= sunk(now);
        // Drawn from under its middle: its light, shadow and culling go by it.
        Vector3d place = place(partial);
        drawn.place = new Vec3(place.x, place.y - sunk(now), place.z);
        drawn.feet.set((float) (feet.x - drawn.place.x), (float) (feet.y - drawn.place.y), (float) (feet.z - drawn.place.z)).div(scale);

        Quaternionf pelvis = boxes.pelvis.turn(partial, new Quaternionf());
        Quaternionf chest = boxes.chest.turn(partial, new Quaternionf());
        if (boxes.chest == boxes.pelvis) drawn.waist.identity();
        else drawn.waist.set(CorpseRagdoll.flip(new Quaternionf(pelvis).conjugate().mul(chest)));
        for (Limb limb : Limb.LIMBS) {
            int i = limb.ordinal();
            Quaternionf turn;
            if (boxes.upper[i] == null) {
                // Its stump goes back to rest.
                turn = new Quaternionf().slerp(boxes.startTurns[i], loose);
            } else {
                Quaternionf upper = boxes.upper[i].turn(partial, new Quaternionf());
                if (boxes.lower[i] != null) {
                    Quaternionf lower = boxes.lower[i].turn(partial, new Quaternionf());
                    Quaternionf bent = new Quaternionf(upper).conjugate().mul(lower);
                    float angle = 2.0F * (float) Math.atan2(bent.w < 0.0F ? -bent.x : bent.x, Math.abs(bent.w));
                    drawn.bend[i] = Math.max(0.0F, limb.isArm() ? angle : -angle);
                }
                turn = CorpseRagdoll.flip(new Quaternionf(limb.isArm() ? chest : pelvis).conjugate().mul(upper));
            }
            Vector3f angles = turn.normalize().getEulerAnglesZYX(new Vector3f());
            drawn.turns[i][0] = angles.x;
            drawn.turns[i][1] = angles.y;
            drawn.turns[i][2] = angles.z;
            drawn.pivots[i] = boxes.startPivots[i];
            drawn.depths[i] = CorpseTuning.LIMB_LIFTS[i] * upSide * settled;
        }
        // The neck goes back to rest; the torso is where the whole body is.
        for (int axis = 0; axis < 3; axis++) {
            drawn.turns[Limb.HEAD.ordinal()][axis] = (float) Math.IEEEremainder(start.turns[Limb.HEAD.ordinal()][axis], Mth.TWO_PI) * loose;
            drawn.turns[BodyPose.TORSO][axis] = 0.0F;
        }
        drawn.settled = settled;
        return drawn;
    }

    /** Under its middle (world), {@code partial} of the way through the last tick. */
    private Vector3d place(double partial) {
        Vector3d chest = boxes.chest.position(partial, new Vector3d());
        Vector3d middle = boxes.pelvis.position(partial, new Vector3d());
        double lowest = Math.min(chest.y, middle.y) - 2.0 * pixel;
        middle.add(chest).mul(0.5);
        middle.y = lowest;
        return middle;
    }

    private double sunk(float now) {
        float share = Mth.clamp((now - sinksAt) / GoreTuning.SPLIT_SINK_TICKS, 0.0F, 1.0F);
        if (share == 0.0F) return 0.0;
        AABB around = around(1.0);
        return share * Math.min(around.getYsize(), pixel / Limb.PIXEL);
    }

    /** Model pixels of the body to the world, as {@link #pose} has it. */
    public Vec3 toWorld(Vector3fc model, float partialTick) {
        float now = Corpses.now(partialTick);
        Vector3d at = boxes.toWorld(model.x(), model.y(), model.z(), partial(now));
        return new Vec3(at.x, at.y - sunk(now), at.z);
    }

    /** Which way is down in the body's model ({@code down} filled in, a unit vector), and how far that way what it lies on is (model pixels). */
    float down(Vector3f down) {
        Vector3f own = new Quaternionf(drawn.turn).conjugate().transform(new Vector3f(0.0F, -1.0F, 0.0F));
        down.set(-own.x, -own.y, own.z);
        double partial = partial(drawnAt);
        double origin = boxes.feet(partial, new Quaternionf()).y + drawn.turn.transform(new Vector3f(0.0F, SOLES * pixel, 0.0F)).y;
        // What hangs, hangs from the shoulders and the neck: the ground is under them.
        double ground = boxes.chest.position(partial, new Vector3d()).y - LYING * pixel;
        return (float) ((origin - ground) / pixel);
    }

    /** What it takes up (world), for culling. */
    AABB box(float partialTick) {
        return around(partial(Corpses.now(partialTick))).inflate((isStiff(dead) ? 1.0 : 0.4) * pixel / Limb.PIXEL);
    }

    /** Around the middles of its boxes. */
    private AABB around(double partial) {
        AABB around = null;
        Vector3d at = new Vector3d();
        for (RigidBox box : ragdoll.boxes()) {
            box.position(partial, at);
            AABB one = new AABB(at.x, at.y, at.z, at.x, at.y, at.z);
            around = around == null ? one : around.minmax(one);
        }
        return around.inflate(2.0 * pixel);
    }

    /** Where its light is taken (world): just above it. */
    Vec3 lightProbe(float partialTick) {
        return pose(partialTick).place.add(0.0, 0.3, 0.0);
    }

    /** The armour it died in, whatever the server says it dropped since. */
    void wearArmour() {
        for (int i = 0; i < ARMOUR.length; i++) {
            if (body.getItemBySlot(ARMOUR[i]) != armour[i]) body.setItemSlot(ARMOUR[i], armour[i]);
        }
    }

    /** Whether the level no longer has its entity: it is drawn on its own. */
    boolean isKept() {
        return body != dead || body.isRemoved();
    }

    boolean isGone() {
        return Corpses.now(0.0F) > sinksAt + GoreTuning.SPLIT_SINK_TICKS || startHeight - place(1.0).y > CorpseTuning.LOST_BELOW;
    }

    /** Has it sink into the ground from now on, if it does not yet. */
    void sink() {
        sinksAt = Math.min(sinksAt, Corpses.now(0.0F));
    }

    /** For the automatic test: it lies there as long again. */
    void linger() {
        sinksAt = Corpses.now(0.0F) + GoreTuning.SPLIT_REMAINS_TICKS;
    }

    boolean isSinking() {
        return Corpses.now(0.0F) >= sinksAt;
    }

    /** For the automatic test. */
    public Ragdoll ragdoll() {
        return ragdoll;
    }
}
