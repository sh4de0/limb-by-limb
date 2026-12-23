package fr.limbbylimb.client.corpse;

import fr.limbbylimb.client.gore.BodyLooks;
import fr.limbbylimb.client.gore.BodyShape;
import fr.limbbylimb.client.gore.GoreTuning;
import fr.limbbylimb.client.gore.GroundFall;
import fr.limbbylimb.client.gore.NeckPlaces;
import fr.limbbylimb.limb.BodyFrame;
import fr.limbbylimb.limb.Limb;
import fr.limbbylimb.limb.LimbBodies;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.EnumSet;
import java.util.Set;

/**
 * A body dead of losing its head, on this client: from how it was last drawn ({@link BodyPose}), it topples,
 * drops to the ground and lies there ({@link Sprawl}, {@link GroundFall}). It keeps what the server forgets
 * with the entity: the limbs it had, its armour. {@link #pose} is the one place that says where the body and
 * each of its parts are; the renderers draw what it returns ({@link DrawnBody}), the blood runs from there.
 */
public final class Corpse {

    /** What a corpse keeps wearing (the helmet went with the head). */
    static final EquipmentSlot[] ARMOUR = {EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    /** Half a torso across (model pixels). */
    private static final float TORSO_HALF_WIDTH = 4.0F;
    /** The soles in the model (pixels, y down). */
    private static final float SOLES = 24.0F;

    /** The entity that died, and what is drawn of it: itself, or for the local player, a stand-in ({@link Corpses}). */
    final LivingEntity dead;
    final LivingEntity body;
    private final Set<Limb> missing;
    private final ItemStack[] armour;
    private final float born;
    private final BodyPose start;
    private final Sprawl sprawl;
    private final GroundFall fall;
    /** Blocks a model pixel is, and the entity's own scale. */
    private final float pixel;
    private final float scale;
    /** From its middle to the ground, lying (blocks), and from its feet to its neck. */
    private final float halfDepth;
    private final double length;
    /** The ground under it, before any drop (world height), and how far into the ground it started. */
    private final Vec3 feet;
    private final double rise;
    /** When it starts to sink into the ground (the corpses' clock). */
    private float sinksAt;
    private final BodyPose drawn = new BodyPose();
    private boolean hitGround;
    /** For the automatic test: how many times it was drawn this frame, and the one before. */
    int draws;
    int drawsBefore;

    Corpse(ClientLevel level, LivingEntity dead, LivingEntity body, Set<Limb> missing, ItemStack[] armour, BodyPose start, boolean held, int earlier, float now) {
        this.dead = dead;
        this.body = body;
        this.missing = missing.isEmpty() ? EnumSet.noneOf(Limb.class) : EnumSet.copyOf(missing);
        this.armour = armour;
        this.start = start;
        this.born = now;
        this.sinksAt = now + GoreTuning.SPLIT_REMAINS_TICKS - GoreTuning.SPLIT_SINK_TICKS;
        this.pixel = Limb.PIXEL * LimbBodies.frameScale(dead);
        this.scale = ownScale(dead);
        BodyShape shape = BodyLooks.drawnShape(dead.getUUID());
        float torso = shape == null ? 2.0F : shape.torsoHalfDepth();
        float lift = Math.floorMod(dead.getId() + earlier, CorpseTuning.BODY_LIFTS) * CorpseTuning.BODY_LIFT_STEP;
        this.halfDepth = (torso + (isBare() ? CorpseTuning.GROUND_GAP : CorpseTuning.ARMOUR_THICKNESS) + lift) * pixel;
        this.length = (SOLES - NeckPlaces.of(dead).y()) * pixel;

        Vector3f up = start.turn.transform(new Vector3f(0.0F, 1.0F, 0.0F));
        Vec3 from = start.place.add(start.feet.x * scale, start.feet.y * scale - height(start.turn), start.feet.z * scale);
        // The same on every client, and not the same again for a player who dies where they did ({@code earlier}).
        RandomSource random = RandomSource.create(dead.getUUID().getLeastSignificantBits() * 31L + Math.round(from.x * 2.0) * 7L + Math.round(from.z * 2.0) + earlier * 101L);
        double size = pixel / Limb.PIXEL;
        this.sprawl = Sprawl.choose(level, start.turn, from, length, size, held, this::holdsItem, limb -> middle(shape, limb), droop(shape, torso, Limb.RIGHT_ARM),
                droop(shape, torso, Limb.RIGHT_LEG), random);
        double ground = sprawl.footprints.get(0).minY - 0.02;
        this.rise = Math.max(0.0, ground - from.y);
        this.feet = from;
        boolean onGround = ground - from.y > -0.03;
        double speed = Math.min(0.0, dead.getY() - dead.yo);
        // The footprints are on the ground: brought to where the body is now, above it.
        this.fall = new GroundFall(sprawl.footprints.stream().map(box -> box.move(0.0, from.y + rise - ground, 0.0)).toList(), onGround, speed);
        // Lying already, it has nothing to hit.
        this.hitGround = Math.abs(up.y) < 0.6F;
    }

    private static float ownScale(LivingEntity entity) {
        //? if >=1.20.5 {
        return entity.getScale();
        //?} else {
        /*return 1.0F;
        *///?}
    }

    /** How far {@code limb} turns for its end to touch the ground its torso lies on (radians). */
    private static float droop(@Nullable BodyShape shape, float torso, Limb limb) {
        if (shape == null) return 0.0F;
        BodyShape.LimbBox box = shape.limb(limb);
        return (float) Math.asin(Mth.clamp((torso - Math.max(Math.abs(box.z0()), Math.abs(box.z1()))) / box.bottom(), 0.0F, 0.3F));
    }

    /** How far {@code limb}'s middle is to the side of where it hangs from (model pixels). */
    private static float middle(@Nullable BodyShape shape, Limb limb) {
        if (shape == null) return limb.axisX(false);
        BodyShape.LimbBox box = shape.limb(limb);
        return (box.x0() + box.x1()) / 2.0F;
    }

    private boolean isBare() {
        for (ItemStack worn : armour) if (!worn.isEmpty()) return false;
        return true;
    }

    private boolean holdsItem(Limb arm) {
        if (!isPresent(arm)) return false;
        boolean main = body.getMainArm() == (arm.isRight() ? HumanoidArm.RIGHT : HumanoidArm.LEFT);
        return !(main ? body.getMainHandItem() : body.getOffhandItem()).isEmpty();
    }

    /** How high a body turned like {@code turn} has its feet's middle above the ground it rests on (blocks): on the edge of its soles, then on its back. */
    private float height(Quaternionf turn) {
        float side = turn.transform(new Vector3f(1.0F, 0.0F, 0.0F)).y;
        float back = turn.transform(new Vector3f(0.0F, 0.0F, 1.0F)).y;
        return halfDepth * Math.abs(back) + TORSO_HALF_WIDTH * pixel * Math.abs(side);
    }

    public boolean isPresent(Limb limb) {
        return !missing.contains(limb);
    }

    /** Where the body and each of its parts are at {@code partialTick}. The same object from one call to the next. */
    BodyPose pose(float partialTick) {
        float age = Math.max(0.0F, Corpses.now(partialTick) - born);
        float toppled = Math.min(1.0F, age / CorpseTuning.FALL_TICKS);
        float down = (float) Math.pow(toppled, CorpseTuning.FALL_EASE);
        float bounce = Mth.clamp((age - CorpseTuning.FALL_TICKS) / CorpseTuning.REBOUND_TICKS, 0.0F, 1.0F);
        down -= CorpseTuning.REBOUND * 4.0F * bounce * (1.0F - bounce);
        start.turn.slerp(sprawl.turn, down, drawn.turn);

        float x = Math.min(1.0F, age / (CorpseTuning.FALL_TICKS + CorpseTuning.LIMB_LAG_TICKS));
        float follow = x * x * (3.0F - 2.0F * x);
        float fling = Mth.sin(Mth.PI * x) * (1.0F - 0.5F * x) * (sprawl.faceDown ? 1.0F : -1.0F) * (startsLying() ? 0.0F : 1.0F);
        for (int part = 0; part <= BodyPose.TORSO; part++) {
            for (int axis = 0; axis < 3; axis++) {
                float to = sprawl.limbs[part][axis];
                float from = to + (float) Math.IEEEremainder(start.turns[part][axis] - to, Mth.TWO_PI);
                drawn.turns[part][axis] = Mth.lerp(follow, from, to);
                drawn.pivots[part][axis] = start.pivots[part][axis];
            }
            drawn.depths[part] = sprawl.depths[part] * follow;
        }
        for (Limb limb : Limb.LIMBS) {
            // Left behind by the falling body: in front of it on its back, behind on its face.
            drawn.turns[limb.ordinal()][0] += fling * (limb.isArm() ? CorpseTuning.ARM_FLING : CorpseTuning.LEG_FLING * (limb.isRight() ? 1.0F : 0.5F));
        }
        drawn.settled = Mth.lerp(follow, start.settled, 1.0F);

        // Drawn from the middle of its length (its light, shadow and culling go by it), standing from its feet.
        Vector3f up = drawn.turn.transform(new Vector3f(0.0F, 1.0F, 0.0F));
        double sunk = Mth.clamp((Corpses.now(partialTick) - sinksAt) / GoreTuning.SPLIT_SINK_TICKS, 0.0F, 1.0F) * (2.2F * halfDepth);
        double ground = feet.y + rise * follow + fall.drop(partialTick) - sunk;
        drawn.place = new Vec3(feet.x + up.x * length / 2.0, ground, feet.z + up.z * length / 2.0);
        drawn.feet.set(-up.x * length / 2.0 / scale, height(drawn.turn) / scale, -up.z * length / 2.0 / scale);
        return drawn;
    }

    private boolean startsLying() {
        return Math.abs(start.turn.transform(new Vector3f(0.0F, 1.0F, 0.0F)).y) < 0.6F;
    }

    /** Model pixels of the body to the world, as {@link #pose} has it. */
    public Vec3 toWorld(Vector3fc model, float partialTick) {
        BodyPose pose = pose(partialTick);
        Vec3 own = new BodyFrame(Vec3.ZERO, 180.0F, pixel / Limb.PIXEL).toWorld(model);
        Vector3f turned = pose.turn.transform(new Vector3f((float) own.x, (float) own.y, (float) own.z));
        return pose.place.add(pose.feet.x * scale + turned.x, pose.feet.y * scale + turned.y, pose.feet.z * scale + turned.z);
    }

    /** Which way is down in the body's model ({@code down} filled in, a unit vector): what hangs from it falls that way. */
    float down(Vector3f down) {
        Vector3f own = new Quaternionf(drawn.turn).conjugate().transform(new Vector3f(0.0F, -1.0F, 0.0F));
        down.set(-own.x, -own.y, own.z);
        return down.y * SOLES + drawn.feet.y * scale / pixel;
    }

    /** What it takes up (world), for culling. */
    AABB box(float partialTick) {
        Vec3 middle = pose(partialTick).place;
        double reach = length * 0.8 + 0.3;
        return new AABB(middle.x - reach, middle.y - 0.5, middle.z - reach, middle.x + reach, middle.y + length + 0.5, middle.z + reach);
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

    /** One tick. Returns the speed it hits the ground at, falling over or down, 0 if it does not now. */
    double tick(ClientLevel level) {
        double landed = fall.tick(level);
        if (!hitGround && Corpses.now(0.0F) - born >= CorpseTuning.FALL_TICKS && fall.isResting()) {
            hitGround = true;
            return 1.0;
        }
        return hitGround ? landed : 0.0;
    }

    /** Whether the level no longer has its entity: it is drawn on its own. */
    boolean isKept() {
        return body != dead || body.isRemoved();
    }

    boolean isGone() {
        return Corpses.now(0.0F) > sinksAt + GoreTuning.SPLIT_SINK_TICKS || fall.isLost();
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
}
