package fr.limbbylimb.client.corpse;

import fr.limbbylimb.limb.BodyPlan;
import fr.limbbylimb.limb.Limb;
import fr.limbbylimb.ragdoll.Joint;
import fr.limbbylimb.ragdoll.Pusher;
import fr.limbbylimb.ragdoll.RagdollWorld;
import fr.limbbylimb.ragdoll.Solid;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Checks how a dead trunk on legs falls, without the game ({@code python tools/ragdoll_checks.py legged}). */
public final class LeggedChecks {

    private static final double PIXEL = 1.0 / 16.0;
    private static final double GAP = 0.55;
    private static final int RUNS = 40;
    private static int failures;

    private record Blocks(List<Solid> solids) implements RagdollWorld {
        static Blocks floor() {
            return new Blocks(new ArrayList<>()).add(-60, -1, -60, 60, 0, 60);
        }

        Blocks add(double x0, double y0, double z0, double x1, double y1, double z1) {
            solids.add(new Solid(x0, y0, z0, x1, y1, z1, 0.36));
            return this;
        }

        @Override
        public boolean collect(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, List<Solid> into) {
            for (Solid s : solids) {
                if (s.maxX() >= minX && s.minX() <= maxX && s.maxY() >= minY && s.minY() <= maxY && s.maxZ() >= minZ && s.minZ() <= maxZ) into.add(s);
            }
            return true;
        }

        @Override
        public double fluidTop(double x, double y, double z) {
            return Double.NaN;
        }
    }

    private LeggedChecks() {}

    private static LeggedMeasures.Piece piece(float x, float y, float z, float x0, float y0, float z0, float x1, float y1, float z1) {
        return new LeggedMeasures.Piece(new float[] {x0, y0, z0, x1, y1, z1}, new float[] {x, y, z});
    }

    private static LeggedMeasures creeper() {
        LeggedMeasures.Piece[] feet = new LeggedMeasures.Piece[4];
        for (int i = 0; i < 4; i++) feet[i] = piece(i % 2 == 0 ? -2 : 2, 18, i < 2 ? -4 : 4, -2, 0, -2, 2, 6, 2);
        return new LeggedMeasures(new LeggedMeasures.Piece[] {piece(0, 6, 0, -4, 0, -2, 4, 12, 2)}, feet, new Limb[4]);
    }

    /** Standing at {@code height}, or thrown about if {@code random} is given. */
    private static CorpseRagdoll.Stance stance(LeggedMeasures measures, double height, double yaw, Random random) {
        float[][] turns = new float[measures.parts()][3];
        float[][] pivots = new float[measures.parts()][];
        for (int i = 0; i < turns.length; i++) {
            pivots[i] = measures.part(i).pivot();
            if (random != null && i >= measures.trunk().length) turns[i][0] = random.nextFloat() * 1.2F - 0.6F;
        }
        Quaterniond turn = new Quaterniond().rotationY(yaw);
        if (random != null) turn.rotateXYZ(random.nextDouble() - 0.5, 0.0, random.nextDouble() - 0.5);
        return new CorpseRagdoll.Stance(new Vector3d(0.5, height, 0.5), turn, turns, pivots);
    }

    public static void main(String[] arguments) {
        Blocks steps = Blocks.floor();
        for (int i = 0; i < 5; i++) steps.add(-60, 0, 1.0 + i, 60, 0.5 * (i + 1), 60);
        Blocks wall = Blocks.floor().add(-60, 0, 1.0, 60, 4, 2.0);
        Blocks post = Blocks.floor().add(0.3, 0, 0.3, 0.7, 1.0, 0.7);
        String[] names = {"standing", "held", "steps", "wall", "post", "shoved"};
        Blocks[] worlds = {Blocks.floor(), Blocks.floor(), steps, wall, post, Blocks.floor()};
        for (int scene = 0; scene < names.length; scene++) creeper(names[scene], worlds[scene], scene);
        longLegs();
        System.out.println(failures == 0 ? "legged: all fine" : "legged: " + failures + " failed");
        if (failures > 0) System.exit(1);
    }

    private static void creeper(String name, Blocks world, int scene) {
        LeggedMeasures measures = creeper();
        int longest = 0;
        int awake = 0;
        int upright = 0;
        double gap = 0.0;
        double deepest = 0.0;
        double shoved = 0.0;
        double micros = 0.0;
        for (int seed = 0; seed < RUNS; seed++) {
            Random random = new Random(seed);
            double height = scene == 0 || scene == 5 ? 0.0 : scene == 4 ? 1.05 : 0.7;
            CorpseRagdoll.Stance now = stance(measures, height, seed, scene == 0 || scene == 5 ? null : random);
            LeggedRagdoll body = new LeggedRagdoll(measures, LeggedBuild.of(BodyPlan.CREEPER), PIXEL, now, null, 0.0, limb -> true, GAP, scene == 1, seed);
            int tick = 0;
            long from = System.nanoTime();
            for (; tick < 600 && !body.ragdoll.isAsleep(); tick++) {
                body.giveWay();
                body.ragdoll.tick(world, List.of());
                for (Joint joint : body.ragdoll.joints()) gap = Math.max(gap, joint.gap());
            }
            micros += (System.nanoTime() - from) / 1000.0 / Math.max(1, tick);
            longest = Math.max(longest, tick);
            if (!body.ragdoll.isAsleep()) awake++;
            Quaternionf turn = body.boxes[0].turn(1.0, new Quaternionf());
            if (turn.transform(new Vector3d(0.0, 1.0, 0.0)).y > 0.7) upright++;
            if (scene < 2) deepest = Math.max(deepest, -body.lowest(1.0));
            if (scene == 5) {
                Vector3d before = body.boxes[0].position(1.0, new Vector3d());
                for (int i = 0; i < 41; i++) {
                    double x = before.x - 2.0 + 0.216 * i;
                    body.ragdoll.tick(world, List.of(new Pusher(x - 0.3, 0.0, before.z - 0.3, x + 0.3, 1.8, before.z + 0.3, 0.216, 0.0, 0.0)));
                }
                shoved += body.boxes[0].position(1.0, new Vector3d()).distance(before) / RUNS;
            }
        }
        System.out.printf(Locale.ROOT, "creeper %-9s asleep within %3d ticks (%d never), %d upright, joints open %.4f, %.4f under the flat, shoved %.2f, %4.0f us a tick%n",
                name, longest, awake, upright, gap, deepest, shoved, micros / RUNS);
        expect(awake == 0, name + ": never rests");
        // Leaning on something, or on splayed feet: seldom.
        expect(upright <= (scene == 0 || scene == 5 ? 0 : scene == 1 ? RUNS / 20 : RUNS / 4), name + ": stays up");
        expect(gap < 0.12, name + ": a joint opens");
        expect(deepest < 0.02, name + ": in the ground");
    }

    /** Two trunk boxes and eight long legs held out sideways, as a spider's: taken over as they were, and at rest in the end. */
    private static void longLegs() {
        LeggedMeasures.Piece[] legs = new LeggedMeasures.Piece[8];
        LeggedBuild.Leg[] hips = new LeggedBuild.Leg[8];
        for (int i = 0; i < 8; i++) {
            int out = i % 2 == 0 ? -1 : 1;
            legs[i] = piece(4 * out, 15, 2 - i / 2, out < 0 ? -15 : -1, -1, -1, out < 0 ? 1 : 15, 1, 1);
            Vector3d down = new Vector3d(-out, -0.9, 0.0).normalize();
            hips[i] = new LeggedBuild.Leg(0.02, down, 1.3, 1.6, down, 0.12);
        }
        LeggedMeasures measures = new LeggedMeasures(new LeggedMeasures.Piece[] {piece(0, 15, 0, -3, -3, -3, 3, 3, 3), piece(0, 15, 9, -5, -4, -6, 5, 4, 6)}, legs, new Limb[8]);
        LeggedBuild build = new LeggedBuild(new double[] {0.15, 0.3}, hips, new int[][] {{0, 2}, {2, 4}, {4, 6}, {1, 3}, {3, 5}, {5, 7}}, 0.0);
        int longest = 0;
        double off = 0.0;
        for (int seed = 0; seed < RUNS; seed++) {
            CorpseRagdoll.Stance now = stance(measures, 0.7, seed, null);
            for (int i = 0; i < 8; i++) {
                now.turns()[2 + i][1] = (i % 2 == 0 ? 1.0F : -1.0F) * (0.785F - 0.39F * (i / 2));
                now.turns()[2 + i][2] = (i % 2 == 0 ? -1.0F : 1.0F) * 0.6F;
            }
            LeggedRagdoll body = new LeggedRagdoll(measures, build, PIXEL, now, null, 0.0, limb -> true, GAP, false, seed);
            for (int i = 0; i < 10; i++) {
                float[] t = now.turns()[i];
                off = Math.max(off, 1.0 - Math.abs(body.partTurn(i, 1.0).dot(new Quaternionf().rotationZYX(t[2], t[1], t[0]))));
            }
            int tick = 0;
            for (; tick < 600 && !body.ragdoll.isAsleep(); tick++) {
                body.giveWay();
                body.ragdoll.tick(Blocks.floor(), List.of());
            }
            longest = Math.max(longest, tick);
        }
        System.out.printf(Locale.ROOT, "long legs asleep within %d ticks, their turns off by %.6f at first%n", longest, off);
        expect(off < 1.0E-4, "long legs: not taken over as they were");
        expect(longest < 600, "long legs: never rests");
    }

    private static void expect(boolean holds, String what) {
        if (holds) return;
        failures++;
        System.out.println("  FAILED " + what);
    }
}
