package fr.limbbylimb.client.gore;

import fr.limbbylimb.limb.Limb;
import fr.limbbylimb.limb.SeveredLimb;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The torn end of a limb, in the limb's own space (model pixels, like a {@code ModelPart}'s cubes: y down
 * from the pivot), as quads ready to draw: what stays on the body ({@link Part#STUMP}: the top of the
 * limb down to {@link Limb#tearY}) or the limb thrown off ({@link Part#SEVERED}: from there to the hand
 * or foot). For the head, in its own space (the neck at 0, the head above): the neck left on top of the
 * torso, and the head with the neck under it. Cut out of the body's own boxes ({@link BodyShape}: a
 * player's, or a mob's). Drawn by {@link StumpRenderer} and {@link HeadRenderer} or
 * {@link SeveredLimbDrawing}; built once per limb, body shape, variant and gore setting, then cached.
 *
 * <p>Nothing is cut flat. The limb is split into columns half a pixel across; each ends at its own
 * length, so the tear is a ragged, stepped surface. The outer ring is the skin, wrapped in the body's
 * own texture, torn along a wavy edge with a few flaps hanging past it and a raw band along it;
 * inside, the flesh bulges past the skin, in bundles; the bone sticks out further, its end showing the
 * marrow, a splinter beside it; strands of sinew hang out, lumps of flesh cling to the edge. The outer
 * layer (sleeve or trouser leg) is a thin shell torn elsewhere than the skin, so the cloth looks ripped.
 * Without gore, the same ragged shape stays but every face shows the skin's own colours, darker inside:
 * no flesh, no bone, no red.
 *
 * <p>The neck is torn the same way, a column 4 pixels across in the colours of the chin: on the torso, a
 * short ragged collar with the hole the spine left at its back (sunk to just above the torso, so that the
 * outer layer's top never hides it); under a torn-off head, a longer piece, the windpipe sticking out at
 * its front and a socket at its back where the spine comes out ({@code SpineMesh}, drawn on its own). The
 * head itself is the vanilla head's box and its hat layer, in the player's skin, or a mob's whole head.
 * A narrow neck (an armour stand's) has no hole for a spine.
 */
public final class TornMesh {

    public enum Part { STUMP, SEVERED }

    /** Which texture a quad is drawn with: the body's (its limb, or its outer layer) or the gore texture. */
    public enum Layer { SKIN, SLEEVE, GORE }

    /**
     * A quad: four corners of {x, y, z, u, v} (model pixels; u and v from 0 to 1 over its texture), its
     * normal and colour (ARGB).
     */
    public record Quad(float[][] corners, Vector3fc normal, int color) {

        /** This quad grown {@code factor} times about the origin, its texels kept. */
        Quad scaled(float factor) {
            float[][] grown = new float[corners.length][];
            for (int i = 0; i < corners.length; i++) {
                float[] corner = corners[i];
                grown[i] = new float[] {corner[0] * factor, corner[1] * factor, corner[2] * factor, corner[3], corner[4]};
            }
            return new Quad(grown, normal, color);
        }
    }

    private record Key(Limb limb, BodyShape shape, int seed, Part part, boolean gore) {}

    /** Where the spine runs through the neck (model pixels): the columns it leaves a hole in, if the neck is this wide. */
    private static final float SPINE_HOLE_NECK = 3.0F;
    private static final float SPINE_HOLE_MIN_X = -1.0F;
    private static final float SPINE_HOLE_MAX_X = 1.0F;
    private static final float SPINE_HOLE_MIN_Z = -0.5F;
    private static final float SPINE_HOLE_MAX_Z = 1.5F;

    private static final Map<Key, TornMesh> CACHE = new HashMap<>();
    private static final int MAX_CACHED = 256;
    /** The columns' width: half a skin pixel. */
    private static final float CELL = 0.5F;
    /** How far the outer layer stands off the limb (vanilla's {@code CubeDeformation} of 0.25). */
    private static final float SHELL = 0.25F;
    private static final float INSIDE_SHADE = 0.8F;
    private static final float PLAIN_INSIDE_SHADE = 0.6F;
    private static final float PLAIN_END_SHADE = 0.72F;
    /** How far the gore's lighting normals are tilted upwards. */
    private static final float WET_LIFT = 1.2F;

    private final Map<Layer, List<Quad>> quads = new EnumMap<>(Layer.class);
    private final Vector3f center;
    private int neckQuads;

    private TornMesh(Vector3f center) {
        this.center = center;
        for (Layer layer : Layer.values()) quads.put(layer, new ArrayList<>());
    }

    /**
     * @param seed the variant: the same for every client (from the player's UUID), so that everyone sees
     *             the same tear
     */
    public static TornMesh of(Limb limb, BodyShape shape, int seed, Part part, boolean gore) {
        if (CACHE.size() > MAX_CACHED) CACHE.clear();
        return CACHE.computeIfAbsent(new Key(limb, shape, seed, part, gore), key -> new Builder(key).build());
    }

    /**
     * A neck stretched by a head being pulled up off it, still on: a column from the top of the torso to
     * the head moved by {@code offset} (model pixels), in the colours of the chin, and with gore, the skin
     * splitting red around its middle as it stretches past {@link GoreTuning#NECK_SPLIT_LIFT}. Built each
     * frame (it changes with the pull).
     */
    public static TornMesh stretchedNeck(Vector3fc offset, boolean gore, BodyShape shape) {
        TornMesh mesh = new TornMesh(new Vector3f());
        float lift = -offset.y();
        if (lift <= 1.0E-3F) return mesh;
        float half = shape.neckWidth() / 2.0F;
        SkinMap chin = shape.head();
        float split = gore ? Math.min(0.4F, (lift - GoreTuning.NECK_SPLIT_LIFT) / lift) : 0.0F;
        for (Direction direction : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST}) {
            if (split <= 0) {
                stretchedSide(mesh, direction, half, 0.0F, 1.0F, offset, chin, Layer.SKIN, null);
                continue;
            }
            float low = 0.5F - split / 2.0F;
            float high = 0.5F + split / 2.0F;
            stretchedSide(mesh, direction, half, 0.0F, low, offset, chin, Layer.SKIN, null);
            stretchedSide(mesh, direction, half * 0.85F, low, high, offset, chin, Layer.GORE, GoreMaterial.WOUND_EDGE);
            stretchedSide(mesh, direction, half, high, 1.0F, offset, chin, Layer.SKIN, null);
        }
        return mesh;
    }

    /** One side of the stretched neck, from {@code from} to {@code to} of the way up, sheared along with the head. */
    private static void stretchedSide(TornMesh mesh, Direction direction, float half, float from, float to, Vector3fc offset, SkinMap chin,
                                      Layer layer, GoreMaterial material) {
        float[][] corners = GoreFaces.corners(direction, -half, half, offset.y() * to, offset.y() * from, -half, half);
        if (material != null) GoreFaces.goreUv(corners, direction, material, RandomSource.create(direction.ordinal()));
        else GoreFaces.skinUv(corners, chin, Direction.UP, Float.NaN);
        for (float[] corner : corners) {
            float t = corner[1] / offset.y();
            corner[0] += offset.x() * t;
            corner[2] += offset.z() * t;
        }
        mesh.quads.get(layer).add(new Quad(corners, new Vector3f(direction.getStepX(), direction.getStepY(), direction.getStepZ()), GoreFaces.grey(0.92F)));
    }

    public List<Quad> quads(Layer layer) {
        return quads.get(layer);
    }

    /** Of a torn-off head, only the neck's skin, without the head on it. */
    List<Quad> neck() {
        return quads.get(Layer.SKIN).subList(0, neckQuads);
    }

    /** The middle of the piece (model pixels): what a severed limb (or head) turns about. */
    public Vector3fc center() {
        return center;
    }

    // --- Building ---

    /** The six sides of a box, named along the limb: towards the tear, towards the kept end, and around. */
    private enum Side { END, BASE, X_MIN, X_MAX, Z_MIN, Z_MAX }

    /** What a face shows. */
    private enum Look {
        SKIN,
        SLEEVE,
        /** The cloth's cut edge and back: the texels of its outer face along the edge. */
        SLEEVE_EDGE,
        /** Without gore, the inside: the skin's texels from the face's own direction (the limb's top for ends), darker. */
        PLAIN,
        GORE
    }

    private static final class Builder {

        private final Limb limb;
        private final Part part;
        private final boolean gore;
        private final boolean head;
        /** Whether the piece goes down (+y) from its kept end to the tear: a limb's stump, a head's neck. */
        private final boolean downward;
        private final RandomSource random;
        private final float x0;
        private final float x1;
        private final float z0;
        private final float z1;
        private final float top;
        private final float bottom;
        /** Nominal length of the piece, from its kept end to the tear. */
        private final float length;
        private final SkinMap skin;
        /** The outer layer, if the body has one on this limb. */
        private final SkinMap sleeve;
        /** The side against the torso, never seen (stumps of arms only). */
        private final Side hidden;
        private final int columnsX;
        private final int columnsZ;
        /** Whether the neck is wide enough to have held a spine. */
        private final boolean spineHole;
        /** Where the limb gives way. */
        private final float tearY;
        /** Each column's length, from the kept end. */
        private final float[][] columns;
        private final TornMesh mesh;
        /** A mob's whole head, if the body is a mob's (else the head is cut from {@link #skin} and {@link #sleeve}). */
        private final List<Quad> headModel;

        Builder(Key key) {
            headModel = key.shape().headModel();
            limb = key.limb();
            part = key.part();
            gore = key.gore();
            random = RandomSource.create(key.seed() * 31L + limb.ordinal() * 2L + part.ordinal());
            head = limb.isHead();
            downward = (part == Part.STUMP) != head;
            BodyShape shape = key.shape();
            float width;
            if (head) {
                width = shape.neckWidth();
                x0 = -width / 2.0F;
                z0 = -width / 2.0F;
                z1 = width / 2.0F;
                // The torso's collar stands up from the torso's top; the head's neck hangs from inside the head.
                top = -GoreTuning.NECK_INSIDE;
                bottom = 0.0F;
                tearY = limb.tearY();
                length = part == Part.STUMP ? GoreTuning.NECK_STUMP : GoreTuning.NECK_INSIDE + limb.tearY();
                skin = shape.head();
                sleeve = shape.hat();
            } else {
                BodyShape.LimbBox box = shape.limb(limb);
                x0 = box.x0();
                width = box.x1() - box.x0();
                z0 = box.z0();
                z1 = box.z1();
                top = box.top();
                bottom = box.bottom();
                tearY = box.tearY(limb);
                length = part == Part.STUMP ? tearY - top : bottom - tearY;
                skin = box.skin();
                sleeve = box.outer();
            }
            x1 = x0 + width;
            spineHole = head && width >= SPINE_HOLE_NECK;
            hidden = part == Part.STUMP && limb.isArm() ? (limb.isRight() ? Side.X_MAX : Side.X_MIN) : null;
            columnsX = Math.max(1, Math.round(width / CELL));
            columnsZ = Math.max(1, Math.round((z1 - z0) / CELL));
            columns = new float[columnsX][columnsZ];
            Vector3f center;
            if (head) center = part == Part.SEVERED ? new Vector3f(SeveredLimb.HEAD_CENTER) : new Vector3f(0.0F, -length / 2.0F, 0.0F);
            else center = new Vector3f((x0 + x1) / 2.0F, part == Part.STUMP ? (top + tearY) / 2.0F : (tearY + bottom) / 2.0F, (z0 + z1) / 2.0F);
            mesh = new TornMesh(center);
        }

        TornMesh build() {
            shapeColumns();
            for (int i = 0; i < columnsX; i++) for (int k = 0; k < columnsZ; k++) column(i, k);
            if (head) {
                // The neck's kept end is inside the head, or on the torso's top: never seen.
                mesh.neckQuads = mesh.quads.get(Layer.SKIN).size();
                if (part == Part.SEVERED) headCube();
            } else {
                // The kept end: the top of the shoulder, or the underside of the hand or foot (a leg stump's is under the body).
                if (part == Part.SEVERED || limb.isArm()) face(Side.BASE, x0, x1, 0, 0, z0, z1, Look.SKIN, null, null, 1.0F);
                if (sleeve != null) sleeve();
            }
            if (gore) {
                float boneEnd = head ? windpipe() : bone();
                // Sinews hang: none stand up out of the collar on the torso.
                if ((!head || part == Part.SEVERED) && hasInside()) sinews();
                chunks(boneEnd);
            }
            return mesh;
        }

        // --- Columns: skin around, flesh inside ---

        private void shapeColumns() {
            // Around the ring, a wavy edge in half pixels, and a few flaps hanging past it.
            List<int[]> ring = ringOrder();
            float[] edge = smoothNoise(ring.size(), 2);
            for (int p = 0; p < ring.size(); p++) {
                int[] cell = ring.get(p);
                columns[cell[0]][cell[1]] = length + snap(edge[p] * (head ? GoreTuning.NECK_JAG : GoreTuning.SKIN_JAG));
            }
            // Flaps hang: none stand up from the collar on the torso.
            int flaps = head && part == Part.STUMP ? 0 : GoreTuning.SKIN_FLAPS;
            for (int f = 0; f < flaps; f++) {
                int start = random.nextInt(ring.size());
                float extra = snap(between(GoreTuning.FLAP_MIN, GoreTuning.FLAP_MAX));
                int width = 1 + random.nextInt(2);
                for (int p = 0; p < width; p++) {
                    int[] cell = ring.get((start + p) % ring.size());
                    columns[cell[0]][cell[1]] += extra - p * CELL;
                }
            }
            // Inside, the flesh, past the skin's edge (just ragged without gore), with a few bundles further out.
            float bulge = gore ? GoreTuning.FLESH_BULGE : CELL * 2;
            // The neck's flesh stays about level with its skin: a collar, not a bulge.
            float past = head ? -CELL : CELL;
            for (int i = 1; i < columnsX - 1; i++) {
                for (int k = 1; k < columnsZ - 1; k++) columns[i][k] = length + past + snap(random.nextFloat() * bulge);
            }
            if (gore && hasInside()) {
                for (int b = 0; b < GoreTuning.MUSCLE_BUNDLES; b++) {
                    int ci = 1 + random.nextInt(columnsX - 2);
                    int ck = 1 + random.nextInt(columnsZ - 2);
                    float extra = snap(GoreTuning.BUNDLE_EXTRA * (0.5F + random.nextFloat()));
                    for (int i = ci; i <= Math.min(ci + 1, columnsX - 2); i++) {
                        for (int k = ck; k <= Math.min(ck + 1, columnsZ - 2); k++) columns[i][k] += extra;
                    }
                }
            }
            if (!spineHole) return;
            // The spine's way: the collar's hole, sunk to just above the torso; the neck's socket the spine comes out of.
            for (int i = 0; i < columnsX; i++) {
                for (int k = 0; k < columnsZ; k++) {
                    if (!isSpineHole(i, k)) continue;
                    columns[i][k] = part == Part.STUMP ? GoreTuning.NECK_HOLE_FLOOR : length - GoreTuning.NECK_SOCKET;
                }
            }
        }

        /** Whether column {@code i}, {@code k} is where the spine ran (the head's neck only). */
        private boolean isSpineHole(int i, int k) {
            if (!spineHole) return false;
            float cx = x0 + (i + 0.5F) * CELL;
            float cz = z0 + (k + 0.5F) * CELL;
            return cx > SPINE_HOLE_MIN_X && cx < SPINE_HOLE_MAX_X && cz > SPINE_HOLE_MIN_Z && cz < SPINE_HOLE_MAX_Z;
        }

        /** The ring's columns in order around the limb. */
        private List<int[]> ringOrder() {
            List<int[]> ring = new ArrayList<>();
            for (int i = 0; i < columnsX; i++) ring.add(new int[] {i, 0});
            for (int k = 1; k < columnsZ; k++) ring.add(new int[] {columnsX - 1, k});
            for (int i = columnsX - 2; i >= 0; i--) ring.add(new int[] {i, columnsZ - 1});
            for (int k = columnsZ - 2; k >= 1; k--) ring.add(new int[] {0, k});
            return ring;
        }

        /** Whether there are columns inside the ring (a limb at least a pixel and a half across each way). */
        private boolean hasInside() {
            return columnsX > 2 && columnsZ > 2;
        }

        private boolean isRing(int i, int k) {
            return i == 0 || k == 0 || i == columnsX - 1 || k == columnsZ - 1;
        }

        private void column(int i, int k) {
            float xa = x0 + i * CELL;
            float za = z0 + k * CELL;
            float xb = xa + CELL;
            float zb = za + CELL;
            float end = columns[i][k];
            GoreMaterial inside = isRing(i, k) ? GoreMaterial.FAT : isSpineHole(i, k) ? GoreMaterial.CAVITY : fleshFor();
            boxFace(Side.END, xa, xb, end, end, za, zb, gore ? Look.GORE : Look.PLAIN, inside, null, 1.0F);
            side(Side.X_MIN, i == 0 ? -1 : columns[i - 1][k], xa, xb, za, zb, end, inside);
            side(Side.X_MAX, i == columnsX - 1 ? -1 : columns[i + 1][k], xa, xb, za, zb, end, inside);
            side(Side.Z_MIN, k == 0 ? -1 : columns[i][k - 1], xa, xb, za, zb, end, inside);
            side(Side.Z_MAX, k == columnsZ - 1 ? -1 : columns[i][k + 1], xa, xb, za, zb, end, inside);
        }

        /**
         * One side of a column: the skin if it is the limb's outside ({@code neighbour} negative), with a
         * raw band along the tear; else what shows past the shorter neighbour.
         */
        private void side(Side side, float neighbour, float xa, float xb, float za, float zb, float end, GoreMaterial inside) {
            if (neighbour < 0) {
                if (side == hidden) return;
                float edge = gore ? Math.min(GoreTuning.WOUND_EDGE, end) : 0.0F;
                boxFace(side, xa, xb, 0, end - edge, za, zb, Look.SKIN, null, null, 1.0F);
                if (edge > 0) boxFace(side, xa, xb, end - edge, end, za, zb, Look.GORE, GoreMaterial.WOUND_EDGE, null, 1.0F);
            } else if (end > neighbour) {
                boxFace(side, xa, xb, neighbour, end, za, zb, gore ? Look.GORE : Look.PLAIN, inside, null, INSIDE_SHADE);
            }
        }

        private GoreMaterial fleshFor() {
            float pick = random.nextFloat();
            return pick < 0.55F ? GoreMaterial.FLESH : pick < 0.85F ? GoreMaterial.FLESH_DARK : GoreMaterial.CLOT;
        }

        // --- The outer layer: a thin shell torn on its own ---

        private void sleeve() {
            float[] alongX = cuts(x0, x1, 0);
            float[] alongZ = cuts(z0, z1, SHELL);
            shellSide(Side.X_MIN, alongZ, x0 - SHELL, x0, true);
            shellSide(Side.X_MAX, alongZ, x1, x1 + SHELL, true);
            shellSide(Side.Z_MIN, alongX, z0 - SHELL, z0, false);
            shellSide(Side.Z_MAX, alongX, z1, z1 + SHELL, false);
            face(Side.BASE, x0 - SHELL, x1 + SHELL, -SHELL, -SHELL, z0 - SHELL, z1 + SHELL, Look.SLEEVE, null, null, 1.0F);
        }

        /** Cuts {@code from}-{@code to} every half pixel, the two end pieces reaching {@code overhang} further (the shell's corners). */
        private static float[] cuts(float from, float to, float overhang) {
            int count = Math.round((to - from) / CELL);
            float[] cuts = new float[count + 1];
            for (int i = 0; i <= count; i++) cuts[i] = from + i * CELL;
            cuts[0] -= overhang;
            cuts[count] += overhang;
            return cuts;
        }

        /**
         * One side of the shell, in pieces between {@code cuts} (along z for the x sides, along x for the z
         * sides), the shell lying between {@code a} and {@code b} across.
         */
        private void shellSide(Side side, float[] cuts, float a, float b, boolean alongZ) {
            if (side == hidden) return;
            int pieces = cuts.length - 1;
            float[] noise = smoothNoise(pieces, 1);
            float[] skinEnds = new float[pieces];
            float[] ends = new float[pieces];
            for (int p = 0; p < pieces; p++) {
                skinEnds[p] = skinEndAt(side, (cuts[p] + cuts[p + 1]) / 2);
                ends[p] = Math.max(CELL, skinEnds[p] + Math.round(noise[p] * GoreTuning.SLEEVE_JAG * 4) / 4.0F);
            }
            Direction outer = direction(side);
            Side before = alongZ ? Side.Z_MIN : Side.X_MIN;
            Side after = alongZ ? Side.Z_MAX : Side.X_MAX;
            for (int p = 0; p < pieces; p++) {
                float xa = alongZ ? a : cuts[p];
                float xb = alongZ ? b : cuts[p + 1];
                float za = alongZ ? cuts[p] : a;
                float zb = alongZ ? cuts[p + 1] : b;
                float end = ends[p];
                float previous = p > 0 ? ends[p - 1] : -SHELL;
                float next = p < pieces - 1 ? ends[p + 1] : -SHELL;
                boxFace(side, xa, xb, -SHELL, end, za, zb, Look.SLEEVE, null, null, 1.0F);
                boxFace(Side.END, xa, xb, end, end, za, zb, Look.SLEEVE_EDGE, null, outer, 1.0F);
                boxFace(opposite(side), xa, xb, Math.min(skinEnds[p], end), end, za, zb, Look.SLEEVE_EDGE, null, outer, INSIDE_SHADE);
                // The x sides' end pieces make the shell's corners: their ends are the outside, the cloth's own texels.
                boolean corner = alongZ && p == 0;
                if (corner) boxFace(before, xa, xb, -SHELL, end, za, zb, Look.SLEEVE, null, null, 1.0F);
                else if (end > previous && before != hidden) boxFace(before, xa, xb, previous, end, za, zb, Look.SLEEVE_EDGE, null, outer, INSIDE_SHADE);
                corner = alongZ && p == pieces - 1;
                if (corner) boxFace(after, xa, xb, -SHELL, end, za, zb, Look.SLEEVE, null, null, 1.0F);
                else if (end > next && after != hidden) boxFace(after, xa, xb, next, end, za, zb, Look.SLEEVE_EDGE, null, outer, INSIDE_SHADE);
            }
        }

        /** The skin's edge under the shell at {@code along} on {@code side}. */
        private float skinEndAt(Side side, float along) {
            boolean alongZ = side == Side.X_MIN || side == Side.X_MAX;
            int count = alongZ ? columnsZ : columnsX;
            int index = Mth.clamp((int) Math.floor((along - (alongZ ? z0 : x0)) / CELL), 0, count - 1);
            return switch (side) {
                case X_MIN -> columns[0][index];
                case X_MAX -> columns[columnsX - 1][index];
                case Z_MIN -> columns[index][0];
                default -> columns[index][columnsZ - 1];
            };
        }

        // --- Bone, sinews, lumps (gore only) ---

        /** The bone, a little off the middle, sticking out past the flesh (or level with its longest bundle), a splinter beside it; returns where it ends. */
        private float bone() {
            // Never thicker than half a thin limb (an enderman's).
            float side = Math.min(limb.isArm() ? GoreTuning.BONE_SIDE_ARM : GoreTuning.BONE_SIDE_LEG, Math.min(x1 - x0, z1 - z0) / 2.0F);
            // A quarter off the half-pixel grid, so that none of its faces lies in a column's.
            float xa = snap((x0 + x1 - side) / 2 + (random.nextInt(3) - 1) * CELL) + CELL / 2;
            float za = snap((z0 + z1 - side) / 2 + (random.nextInt(3) - 1) * CELL) + CELL / 2;
            float xb = xa + side;
            float zb = za + side;
            float around = Float.MAX_VALUE;
            float under = 0.0F;
            for (int i = 0; i < columnsX; i++) {
                for (int k = 0; k < columnsZ; k++) {
                    float cx = x0 + (i + 0.5F) * CELL;
                    float cz = z0 + (k + 0.5F) * CELL;
                    if (cx > xa - CELL && cx < xb + CELL && cz > za - CELL && cz < zb + CELL) {
                        around = Math.min(around, columns[i][k]);
                        under = Math.max(under, columns[i][k]);
                    }
                }
            }
            float end = Math.max(under + CELL, length + between(GoreTuning.BONE_OUT_MIN, GoreTuning.BONE_OUT_MAX));
            box(xa, xb, around - CELL, end, za, zb, GoreMaterial.BONE, GoreMaterial.MARROW, 1.0F);
            float splinter = CELL * 0.75F;
            float sx = random.nextBoolean() ? xb - splinter * 0.6F : xa - splinter * 0.4F;
            float sz = random.nextBoolean() ? zb - splinter * 0.6F : za - splinter * 0.4F;
            // Its base off the grid too: the bone's end may be on it.
            box(sx, sx + splinter, end - 1.0F - CELL / 4, end + between(0.5F, 1.0F), sz, sz + splinter, GoreMaterial.BONE, GoreMaterial.BONE, 0.92F);
            return end;
        }

        /** The head: a mob's model of it, or the vanilla head's box and its hat layer, every face in the player's skin. */
        private void headCube() {
            if (headModel != null) {
                mesh.quads.get(Layer.SKIN).addAll(headModel);
                return;
            }
            cube(skin, Layer.SKIN);
            if (sleeve != null) cube(sleeve, Layer.SLEEVE);
        }

        private void cube(SkinMap box, Layer layer) {
            for (Direction direction : Direction.values()) {
                float[][] corners = GoreFaces.corners(direction, box.minX(), box.maxX(), box.minY(), box.maxY(), box.minZ(), box.maxZ());
                GoreFaces.skinUv(corners, box, direction, Float.NaN);
                Vector3f normal = new Vector3f(direction.getStepX(), direction.getStepY(), direction.getStepZ());
                mesh.quads.get(layer).add(new Quad(corners, normal, GoreFaces.grey(1.0F)));
            }
        }

        /** The windpipe, at the front of the neck, its rings of cartilage (sticking out past the flesh under a head); returns where it ends. */
        private float windpipe() {
            // A quarter off the half-pixel grid on every side, like the bone: no face in a column's plane.
            float xa = -0.75F;
            float za = z0 + CELL * 0.5F;
            float around = Float.MAX_VALUE;
            for (int i = 0; i < columnsX; i++) {
                float cx = x0 + (i + 0.5F) * CELL;
                // Every column it crosses: its base stays under them all.
                if (cx > xa - CELL / 2 && cx < xa + 1.5F + CELL / 2) {
                    for (int k = 0; k <= 2; k++) around = Math.min(around, columns[i][k]);
                }
            }
            // Flush with the collar on the torso, sticking out a little under the head.
            float end = part == Part.STUMP ? length - CELL / 2 - CELL / 4 : length + between(0.1F, 0.4F);
            box(xa, xa + 1.5F, around - CELL - CELL / 4, end, za, za + 1.0F, GoreMaterial.DISC, GoreMaterial.CAVITY, 1.0F);
            return end;
        }

        /** Strands hanging out of the flesh, each fraying into a thinner, darker end. */
        private void sinews() {
            for (int s = 0; s < GoreTuning.SINEWS; s++) {
                int i = 1 + random.nextInt(columnsX - 2);
                int k = 1 + random.nextInt(columnsZ - 2);
                float xa = x0 + i * CELL + 0.0625F;
                float za = z0 + k * CELL + 0.0625F;
                float end = columns[i][k] + between(GoreTuning.SINEW_OUT_MIN, GoreTuning.SINEW_OUT_MAX);
                box(xa, xa + 0.375F, columns[i][k] - CELL, end, za, za + 0.375F, GoreMaterial.SINEW, GoreMaterial.SINEW, 0.8F);
                box(xa + 0.0625F, xa + 0.25F, end - 0.25F, end + between(0.5F, 1.0F), za + 0.125F, za + 0.3125F,
                        GoreMaterial.SINEW, GoreMaterial.CLOT, 0.7F);
            }
        }

        /** Lumps of flesh stuck on the torn edge, pushed out to overhang it. */
        private void chunks(float boneEnd) {
            List<int[]> ring = ringOrder();
            for (int c = 0; c < GoreTuning.CHUNKS; c++) {
                int[] cell = ring.get(random.nextInt(ring.size()));
                boolean xEdge = cell[0] == 0 || cell[0] == columnsX - 1;
                boolean zEdge = cell[1] == 0 || cell[1] == columnsZ - 1;
                if (hidden != null && xEdge && (hidden == Side.X_MAX) == (cell[0] == columnsX - 1)) continue;
                float size = between(GoreTuning.CHUNK_MIN, GoreTuning.CHUNK_MAX);
                float cx = x0 + (cell[0] + 0.5F) * CELL;
                float cz = z0 + (cell[1] + 0.5F) * CELL;
                float out = size * 0.35F;
                if (xEdge) cx += Math.signum(cx - (x0 + x1) / 2) * out;
                if (zEdge) cz += Math.signum(cz) * out;
                float from = Math.min(columns[cell[0]][cell[1]], boneEnd) - size * 0.4F;
                GoreMaterial material = random.nextFloat() < 0.6F ? GoreMaterial.FLESH : GoreMaterial.FLESH_DARK;
                box(cx - size / 2, cx + size / 2, from, from + size, cz - size / 2, cz + size / 2, material, material, 0.95F);
            }
        }

        /** A whole box of gore: its sides of one material, its torn end of another. */
        private void box(float xa, float xb, float ta, float tb, float za, float zb, GoreMaterial sides, GoreMaterial end,
                         float shade) {
            boxFace(Side.END, xa, xb, ta, tb, za, zb, Look.GORE, end, null, shade);
            boxFace(Side.BASE, xa, xb, ta, tb, za, zb, Look.GORE, sides, null, shade * INSIDE_SHADE);
            for (Side side : new Side[] {Side.X_MIN, Side.X_MAX, Side.Z_MIN, Side.Z_MAX}) {
                boxFace(side, xa, xb, ta, tb, za, zb, Look.GORE, sides, null, shade);
            }
        }

        // --- Faces ---

        /** The face of a box on {@code side}: its sides span {@code ta}-{@code tb}, its ends lie at one of them. */
        private void boxFace(Side side, float xa, float xb, float ta, float tb, float za, float zb, Look look,
                             GoreMaterial material, Direction from, float shade) {
            switch (side) {
                case END -> face(side, xa, xb, tb, tb, za, zb, look, material, from, shade);
                case BASE -> face(side, xa, xb, ta, ta, za, zb, look, material, from, shade);
                case X_MIN -> face(side, xa, xa, ta, tb, za, zb, look, material, from, shade);
                case X_MAX -> face(side, xb, xb, ta, tb, za, zb, look, material, from, shade);
                case Z_MIN -> face(side, xa, xb, ta, tb, za, za, look, material, from, shade);
                case Z_MAX -> face(side, xa, xb, ta, tb, zb, zb, look, material, from, shade);
            }
        }

        /**
         * One face, given along the limb ({@code ta}-{@code tb}: from the kept end towards the tear, equal
         * for an end), turned into the limb's space and the corner order of a vanilla box's face.
         *
         * @param from for the cloth's cut edge, the outer face whose texels it shows
         */
        private void face(Side side, float xa, float xb, float ta, float tb, float za, float zb, Look look,
                          GoreMaterial material, Direction from, float shade) {
            if (tb < ta || side != Side.END && side != Side.BASE && tb - ta < 1.0E-4F) return;
            Direction direction = switch (side) {
                case END -> downward ? Direction.UP : Direction.DOWN;
                case BASE -> downward ? Direction.DOWN : Direction.UP;
                default -> direction(side);
            };
            float[][] corners = GoreFaces.corners(direction, xa, xb, downward ? top + ta : bottom - tb, downward ? top + tb : bottom - ta, za, zb);
            Layer layer = Layer.SKIN;
            float tint = shade;
            switch (look) {
                // The neck has no skin of its own: the chin's, the head's underside.
                case SKIN -> GoreFaces.skinUv(corners, skin, head ? Direction.UP : direction, Float.NaN);
                case SLEEVE -> {
                    layer = Layer.SLEEVE;
                    GoreFaces.skinUv(corners, sleeve, direction, Float.NaN);
                }
                case SLEEVE_EDGE -> {
                    layer = Layer.SLEEVE;
                    float edge = Math.max(-SHELL, tb - 0.05F);
                    GoreFaces.skinUv(corners, sleeve, from, downward ? top + edge : bottom - edge);
                }
                case PLAIN -> {
                    boolean end = direction.getAxis() == Direction.Axis.Y;
                    GoreFaces.skinUv(corners, skin, head ? Direction.UP : end ? Direction.DOWN : direction, Float.NaN);
                    tint *= end ? PLAIN_END_SHADE : PLAIN_INSIDE_SHADE;
                }
                case GORE -> {
                    layer = Layer.GORE;
                    GoreFaces.goreUv(corners, direction, material, random);
                    tint *= 0.9F + 0.1F * random.nextFloat();
                }
            }
            int color = GoreFaces.grey(tint);
            Vector3f normal = new Vector3f(direction.getStepX(), direction.getStepY(), direction.getStepZ());
            // Wet flesh catches the light: lit as if turned partly upwards (y is down here), so the torn end of a
            // stump, which faces the ground, is not left in the dark.
            if (layer == Layer.GORE) normal.add(0.0F, -WET_LIFT, 0.0F).normalize();
            mesh.quads.get(layer).add(new Quad(corners, normal, color));
        }

        private static Direction direction(Side side) {
            return switch (side) {
                case X_MIN -> Direction.WEST;
                case X_MAX -> Direction.EAST;
                case Z_MIN -> Direction.NORTH;
                case Z_MAX -> Direction.SOUTH;
                case END, BASE -> throw new IllegalArgumentException("not a side around the limb: " + side);
            };
        }

        private static Side opposite(Side side) {
            return switch (side) {
                case X_MIN -> Side.X_MAX;
                case X_MAX -> Side.X_MIN;
                case Z_MIN -> Side.Z_MAX;
                case Z_MAX -> Side.Z_MIN;
                case END -> Side.BASE;
                case BASE -> Side.END;
            };
        }

        // --- Randomness ---

        /** {@code count} values from -1 to 1, each close to its neighbours (wrapping around). */
        private float[] smoothNoise(int count, int passes) {
            float[] values = new float[count];
            for (int i = 0; i < count; i++) values[i] = random.nextFloat() * 2 - 1;
            for (int pass = 0; pass < passes; pass++) {
                float[] smoothed = new float[count];
                for (int i = 0; i < count; i++) {
                    smoothed[i] = (values[(i + count - 1) % count] + 2 * values[i] + values[(i + 1) % count]) / 4;
                }
                values = smoothed;
            }
            float peak = 1.0E-3F;
            for (float value : values) peak = Math.max(peak, Math.abs(value));
            for (int i = 0; i < count; i++) values[i] /= peak;
            return values;
        }

        private float between(float min, float max) {
            return min + random.nextFloat() * (max - min);
        }

        private static float snap(float value) {
            return Math.round(value / CELL) * CELL;
        }
    }
}
