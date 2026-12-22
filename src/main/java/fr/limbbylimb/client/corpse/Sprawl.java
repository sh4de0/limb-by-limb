package fr.limbbylimb.client.corpse;

import fr.limbbylimb.client.gore.GroundFall;
import fr.limbbylimb.limb.Limb;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * How a body comes to lie: on its back or its face, which way, and where its limbs end up. Chosen once,
 * when it starts to fall ({@link #choose}), from the room around it: it had rather fall as chance has it
 * (the same for every client), but not into a wall nor over a ledge.
 */
final class Sprawl {

    /** The body's turn, lying. */
    final Quaternionf turn;
    final boolean faceDown;
    /** The turn of each limb, lying (xRot, yRot, zRot). */
    final float[][] limbs;
    /** How far each part is from its place towards the back (model pixels, as {@link BodyPose#depths}). */
    final float[] depths;
    /** What it rests on, for the feet at the place it was chosen for. */
    final List<AABB> footprints;

    private Sprawl(Quaternionf turn, boolean faceDown, float[][] limbs, float[] depths, List<AABB> footprints) {
        this.turn = turn;
        this.faceDown = faceDown;
        this.limbs = limbs;
        this.depths = depths;
        this.footprints = footprints;
    }

    /** One way of lying: which way the body points, from its feet to its neck (a yaw), and how good it is. */
    private record Way(float yaw, boolean faceDown, double cost, List<AABB> footprints) {}

    /**
     * For a body now turned as {@code from}, its feet at {@code feet} (world), {@code length} blocks from feet
     * to neck, {@code size} times a player's; {@code pushedBack}: something in front of it, it falls on its back;
     * {@code holds}: which arms hold something, laid flat with it; {@code middles}: how far each limb's middle
     * is to the side of its pivot (model pixels, {@code +x}); {@code droop}: how far down a limb goes to
     * touch the ground, from its middle (radians).
     */
    static Sprawl choose(ClientLevel level, Quaternionf from, Vec3 feet, double length, double size, boolean pushedBack,
                         Predicate<Limb> holds, Function<Limb, Float> middles, float armDroop, float legDroop, RandomSource random) {
        Vector3f up = from.transform(new Vector3f(0.0F, 1.0F, 0.0F));
        Vector3f back = from.transform(new Vector3f(0.0F, 0.0F, 1.0F));
        float chance = random.nextFloat();
        float turned = (random.nextFloat() * 2.0F - 1.0F) * CorpseTuning.TURN_AT_RANDOM;
        Way best = null;
        double ground = ground(level, feet, size);
        if (Math.abs(up.y) < 0.6F) {
            // Lying already (it crawled): it stays as it is.
            best = way(level, new Vec3(feet.x, ground, feet.z), yaw(up), back.y > 0.0F, length, size, 0.0);
        } else {
            boolean faceDown = !pushedBack && chance < CorpseTuning.FACE_DOWN_CHANCE;
            float backYaw = yaw(back);
            for (int side = 0; side < 2; side++) {
                boolean down = faceDown == (side == 0);
                for (int step = 0; step <= 180; step += CorpseTuning.TURN_STEP) {
                    for (int sign = 1; sign >= -1; sign -= 2) {
                        float yaw = backYaw + (down ? 180.0F : 0.0F) + turned + sign * step;
                        // Held in front of someone, away from them comes first.
                        double cost = step / 120.0 + (side == 0 ? 0.0 : pushedBack ? 1.2 : 0.4);
                        Way way = way(level, new Vec3(feet.x, ground, feet.z), yaw, down, length, size, cost);
                        if (best == null || way.cost < best.cost) best = way;
                    }
                }
            }
        }
        Quaternionf turn = new Quaternionf().rotationY((float) Math.toRadians(180.0F - (best.faceDown ? best.yaw : best.yaw + 180.0F)))
                .rotateX(best.faceDown ? -Mth.HALF_PI : Mth.HALF_PI);
        float[][] limbs = limbs(best.faceDown, holds, armDroop, legDroop, random);
        return new Sprawl(turn, best.faceDown, limbs, depths(best.faceDown, limbs, middles), best.footprints);
    }

    /** The yaw an entity facing along {@code direction} would have. */
    private static float yaw(Vector3f direction) {
        return (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
    }

    /** Lying from {@code feet} (on the ground) towards {@code yaw}: the worse the less it has under it, and the more is in its way. */
    private static Way way(ClientLevel level, Vec3 feet, float yaw, boolean faceDown, double length, double size, double cost) {
        double angle = Math.toRadians(yaw);
        Vec3 along = new Vec3(-Math.sin(angle), 0.0, Math.cos(angle));
        List<AABB> footprints = new ArrayList<>();
        footprints.add(footprint(feet, size));
        for (double share : CorpseTuning.FOOTPRINTS) {
            AABB footprint = footprint(feet.add(along.scale(length * share)), size);
            if (!level.noCollision(footprint)) {
                // A wall: it would not hold it up either.
                cost += 3.0;
                continue;
            }
            footprints.add(footprint);
            if (!GroundFall.holdsUp(level, footprint)) cost += 0.7;
        }
        return new Way(yaw, faceDown, cost, footprints);
    }

    private static AABB footprint(Vec3 at, double size) {
        double half = CorpseTuning.FOOTPRINT_HALF * size;
        return new AABB(at.x - half, at.y + 0.02, at.z - half, at.x + half, at.y + 0.02 + CorpseTuning.FOOTPRINT_HEIGHT * size, at.z + half);
    }

    /** The height of the ground under {@code feet}, or just above them if they are in it; their own if there is none near. */
    private static double ground(ClientLevel level, Vec3 feet, double size) {
        AABB footprint = footprint(feet, size);
        double y = 0.0;
        while (y < CorpseTuning.GROUND_RISE && !level.noCollision(footprint.move(0.0, y, 0.0))) y += 0.02;
        if (y > 0.0) return y < CorpseTuning.GROUND_RISE ? feet.y + y : feet.y;
        while (y > -CorpseTuning.GROUND_SEARCH) {
            if (GroundFall.holdsUp(level, footprint.move(0.0, y, 0.0))) return feet.y + y;
            y -= 0.04;
        }
        return feet.y;
    }

    /** Each limb a little above the torso, at its own height; one turned over on its side brought back to the middle of the body's depth. */
    private static float[] depths(boolean faceDown, float[][] limbs, Function<Limb, Float> middles) {
        float[] depths = new float[limbs.length];
        for (Limb limb : Limb.LIMBS) {
            float lift = CorpseTuning.LIMB_LIFTS[limb.ordinal()];
            depths[limb.ordinal()] = (faceDown ? lift : -lift) + middles.apply(limb) * Mth.sin(limbs[limb.ordinal()][1]);
        }
        return depths;
    }

    private static float[][] limbs(boolean faceDown, Predicate<Limb> holds, float armDroop, float legDroop, RandomSource random) {
        float[][] turns = new float[BodyPose.TORSO + 1][3];
        for (Limb limb : Limb.LIMBS) {
            float spread;
            if (!limb.isArm()) spread = Mth.lerp(random.nextFloat(), CorpseTuning.LEG_SPREAD_MIN, CorpseTuning.LEG_SPREAD_MAX);
            else if (random.nextFloat() < CorpseTuning.ARM_ABOVE_CHANCE) spread = Mth.lerp(random.nextFloat(), CorpseTuning.ARM_ABOVE_MIN, CorpseTuning.ARM_ABOVE_MAX);
            else spread = Mth.lerp(random.nextFloat(), CorpseTuning.ARM_SPREAD_MIN, CorpseTuning.ARM_SPREAD_MAX);
            float side = limb.isRight() ? 1.0F : -1.0F;
            float[] turn = turns[limb.ordinal()];
            // Its end down to the ground: behind it on its back, in front on its face.
            turn[0] = (limb.isArm() ? armDroop : legDroop) * (faceDown ? -1.0F : 1.0F);
            // What a hand holds sticks out of the front of the arm: turned over, it lies flat.
            turn[1] = limb.isArm() && holds.test(limb) ? side * Mth.HALF_PI : 0.0F;
            if (turn[1] != 0.0F) turn[0] = 0.0F;
            turn[2] = side * spread;
        }
        return turns;
    }
}
