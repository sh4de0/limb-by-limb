package fr.limbbylimb.client.gore;

import fr.limbbylimb.client.grab.SplitPose;
import fr.limbbylimb.client.render.ModelFace;
import fr.limbbylimb.limb.BodyKind;
import fr.limbbylimb.limb.Limb;
import fr.limbbylimb.limb.LimbTuning;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

//? if >=26.1 {
/*import fr.limbbylimb.client.render.mc26.ModelGeometry;
*///?} else {
import fr.limbbylimb.client.render.mc1.ModelGeometry;
//?}

/**
 * The two halves of a body being split in half, as quads in its model's pixels ({@link TornMesh.Quad}),
 * cut from the model's own head and torso boxes as posed this frame: each face is cut at the middle plane
 * (x = 0), into slices along the height, and every corner placed by the {@link SplitPose}, texture
 * included, each slice cut on the torn edge there. The cut itself shows inside each half ({@link #cut}),
 * strands of flesh across it until they snap: flesh, the spine split down its length
 * and the skull's bone with gore on, the body's own texels darkened without (and a skeleton's or an armour
 * stand's, which do not bleed). One half with its limbs ({@link #half}): what lies on the ground once the
 * body is gone ({@link SplitRemains}). Built anew each frame: a pure function of the
 * parts and the pose.
 */
final class SplitMesh {

    /** The slices the faces are cut into above the hinge (pixels): enough for the bend to look round. */
    private static final float SLICE = 0.5F;
    /** The cut's faces sit this far inside each half: the two halves' never meet, even where they still almost touch. */
    private static final float CUT_INSET = 0.06F;
    /** The skull's bone around the cut head, the spine's column down the cut torso (pixels from the back). */
    private static final float SKULL_BONE = 0.8F;
    private static final float SPINE_BACK = 0.35F;
    private static final float SPINE_DEPTH = 1.5F;
    private static final float CORD = 0.35F;
    private static final float DISC_SHARE = 0.3F;
    private static final float NO_GORE_SHADE = 0.42F;
    private static final float NO_GORE_BONE_SHADE = 0.75F;
    /** A strand thins this much (share of its width) as it stretches to its snap; snapped, each end hangs this long (share of the gap it snapped at), this thick, drooping. */
    private static final float STRAND_THINNING = 0.6F;
    private static final float STRAND_END = 0.45F;
    private static final float STRAND_END_WIDTH = 0.7F;
    private static final float STRAND_DROOP = 0.6F;

    /** Both halves, for {@link #of}. */
    private static final float BOTH = 0.0F;

    final List<TornMesh.Quad> skin = new ArrayList<>();
    /** The halves this mesh is made of: both, or one ({@link #half}). */
    private float[] sides;
    final List<TornMesh.Quad> cut = new ArrayList<>();
    /** Whether {@link #cut} is in the gore texture (else in the body's). */
    final boolean gore;

    private SplitMesh(boolean gore) {
        this.gore = gore;
    }

    /** The lowest any of it goes (the largest y: model pixels, y down). */
    float lowest() {
        float lowest = -Float.MAX_VALUE;
        for (List<TornMesh.Quad> quads : List.of(skin, cut)) {
            for (TornMesh.Quad quad : quads) for (float[] c : quad.corners()) lowest = Math.max(lowest, c[1]);
        }
        return lowest;
    }

    /** Its extent across the ground (model pixels): min x, max x, min z, max z. */
    float[] extent() {
        float[] extent = {Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE};
        for (List<TornMesh.Quad> quads : List.of(skin, cut)) {
            for (TornMesh.Quad quad : quads) {
                for (float[] c : quad.corners()) {
                    extent[0] = Math.min(extent[0], c[0]);
                    extent[1] = Math.max(extent[1], c[0]);
                    extent[2] = Math.min(extent[2], c[2]);
                    extent[3] = Math.max(extent[3], c[2]);
                }
            }
        }
        return extent;
    }

    /** Both halves of {@code body} bent as {@code split} says, without its limbs (the model's own are drawn). */
    static SplitMesh of(SplitRenderer.Body body, SplitPose split) {
        return of(body, split, BOTH);
    }

    /** One half of {@code body} ({@code side}, 1: its left, -1: its right) as it lies, its limbs with it. */
    static SplitMesh half(SplitRenderer.Body body, SplitPose split, float side) {
        return of(body, split, side);
    }

    private static SplitMesh of(SplitRenderer.Body body, SplitPose split, float only) {
        SplitMesh mesh = new SplitMesh(body.gore() && body.kind().bleeds());
        mesh.sides = only == BOTH ? new float[] {1.0F, -1.0F} : new float[] {only};
        Matrix4f root = new Matrix4f();
        if (body.root() != null) transform(body.root(), root);
        float[] noGoreUv = null;
        for (ModelPart part : body.head()) noGoreUv = mesh.split(part, root, split, noGoreUv);
        for (ModelPart part : body.torso()) noGoreUv = mesh.split(part, root, split, noGoreUv);
        Box head = body.head().isEmpty() ? null : box(body.head().get(0), root);
        Box torso = body.torso().isEmpty() ? null : box(body.torso().get(0), root);
        for (float side : mesh.sides) {
            if (head != null) mesh.cutHead(head, side, split, noGoreUv);
            if (torso != null) mesh.cutTorso(torso, side, split, noGoreUv, body.kind());
        }
        if (mesh.gore && only == BOTH && !split.isApart()) mesh.strands(split);
        if (only != BOTH) {
            // The limbs of that half: on its side of the middle, where the split put them.
            for (ModelPart part : body.limbs()) if (Math.signum(part.x) == only) mesh.rigid(part, root);
        }
        mesh.stumps(body.stumps(), split, root);
        return mesh;
    }

    /**
     * The stumps of the limbs {@code stumps}' body lost, each where its limb hangs from its half: turned
     * with the half, and a little of the limb's own swing, as {@link StumpRenderer} keeps it.
     */
    private void stumps(SplitRenderer.Stumps stumps, SplitPose split, Matrix4f root) {
        for (Limb limb : Limb.LIMBS) {
            if (stumps.present().test(limb)) continue;
            float side = limb.isRight() ? -1.0F : 1.0F;
            if (!onSides(side)) continue;
            ModelPart part = stumps.parts().apply(limb);
            //? if >=26.1 {
            /*float turn = split.turn(side, part.getInitialPose().y());
            *///?} else {
            float turn = split.turn(side, part.getInitialPose().y);
            //?}
            float swing = GoreTuning.STUMP_SWING;
            Matrix4f matrix = new Matrix4f(root).translate(part.x, part.y, part.z)
                    .rotateZYX(turn + swing * (part.zRot - turn), swing * part.yRot, swing * part.xRot);
            Matrix3f normals = matrix.normal(new Matrix3f());
            TornMesh mesh = TornMesh.of(limb, stumps.shape(), stumps.seed(), TornMesh.Part.STUMP, gore);
            placeAll(mesh.quads(TornMesh.Layer.SKIN), matrix, normals, skin);
            if (stumps.showsOuterLayer().test(limb)) placeAll(mesh.quads(TornMesh.Layer.SLEEVE), matrix, normals, skin);
            if (gore) placeAll(mesh.quads(TornMesh.Layer.GORE), matrix, normals, cut);
        }
    }

    private boolean onSides(float side) {
        for (float s : sides) if (s == side) return true;
        return false;
    }

    /** {@code quads} placed by {@code matrix} (texels kept), added to {@code into}. */
    private static void placeAll(List<TornMesh.Quad> quads, Matrix4f matrix, Matrix3f normals, List<TornMesh.Quad> into) {
        Vector3f at = new Vector3f();
        for (TornMesh.Quad quad : quads) {
            float[][] corners = new float[quad.corners().length][];
            for (int i = 0; i < corners.length; i++) {
                float[] c = quad.corners()[i];
                matrix.transformPosition(c[0], c[1], c[2], at);
                corners[i] = new float[] {at.x, at.y, at.z, c[3], c[4]};
            }
            into.add(new TornMesh.Quad(corners, normals.transform(new Vector3f(quad.normal())).normalize(), quad.color()));
        }
    }

    // --- The skin, cut and bent ---

    /** {@code part} (and its children) cut in two and bent; returns texture coordinates for a no-gore cut, the first box's. */
    @Nullable
    private float[] split(ModelPart part, Matrix4f parent, SplitPose split, @Nullable float[] noGoreUv) {
        if (!part.visible) return noGoreUv;
        Matrix4f matrix = transform(part, new Matrix4f(parent));
        Matrix3f normals = matrix.normal(new Matrix3f());
        if (!part.skipDraw) {
            for (ModelPart.Cube cube : ModelGeometry.cubes(part)) {
                for (ModelFace face : ModelGeometry.faces(cube)) {
                    List<float[]> corners = corners(face, matrix);
                    Vector3f normal = normals.transform(new Vector3f(face.normal())).normalize();
                    if (noGoreUv == null) noGoreUv = middleUv(corners);
                    for (float side : sides) bent(corners, normal, side, split, skin, -1, Float.NaN);
                }
            }
        }
        for (ModelPart child : ModelGeometry.children(part).values()) noGoreUv = split(child, matrix, split, noGoreUv);
        return noGoreUv;
    }

    /** {@code part} (and its children) as posed, whole: a limb, which goes with its half (posed so by the grab). */
    private void rigid(ModelPart part, Matrix4f parent) {
        if (!part.visible) return;
        Matrix4f matrix = transform(part, new Matrix4f(parent));
        Matrix3f normals = matrix.normal(new Matrix3f());
        if (!part.skipDraw) {
            for (ModelPart.Cube cube : ModelGeometry.cubes(part)) {
                for (ModelFace face : ModelGeometry.faces(cube)) {
                    List<float[]> corners = corners(face, matrix);
                    Vector3f normal = normals.transform(new Vector3f(face.normal())).normalize();
                    emit(corners, normal, skin, -1);
                }
            }
        }
        for (ModelPart child : ModelGeometry.children(part).values()) rigid(child, matrix);
    }

    /**
     * The polygon {@code polygon}, its part in the half {@code side}: below the hinge cut at the middle,
     * above it cut into slices along the height, each cut on the torn edge there ({@link SplitPose#cutX}),
     * each corner placed by the bend and each slice's normal turned as its middle is. A polygon of the cut
     * itself ({@code cutInset} not NaN) is not cut but laid on the torn edge, that far inside its half.
     */
    private static void bent(List<float[]> polygon, Vector3f normal, float side, SplitPose split, List<TornMesh.Quad> into, int color,
                             float cutInset) {
        float top = Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;
        for (float[] c : polygon) {
            top = Math.min(top, c[1]);
            bottom = Math.max(bottom, c[1]);
        }
        float hinge = split.hinge();
        // A face across the height (a box's top or bottom): one piece, on the torn edge at its height.
        if (bottom - top < 1.0E-4F) {
            List<float[]> piece = onEdge(polygon, side, top < hinge ? split.cutX(top) : 0.0F, cutInset);
            if (piece.size() >= 3) placed(piece, normal, side, split, top, into, color);
            return;
        }
        if (bottom > hinge) {
            List<float[]> below = onEdge(slab(polygon, Math.max(top, hinge), bottom), side, 0.0F, cutInset);
            if (below.size() >= 3) placed(below, normal, side, split, (Math.max(top, hinge) + bottom) / 2.0F, into, color);
        }
        // The slices on one grid for every face, so that each tooth of the torn edge is the same everywhere.
        float end = Math.min(bottom, hinge);
        for (int k = Mth.floor((top - SplitPose.TOP) / SLICE); SplitPose.TOP + k * SLICE < end - 1.0E-4F; k++) {
            float y0 = Math.max(top, SplitPose.TOP + k * SLICE);
            float y1 = Math.min(end, SplitPose.TOP + (k + 1) * SLICE);
            if (y1 - y0 < 1.0E-4F) continue;
            List<float[]> slice = onEdge(slab(polygon, y0, y1), side, split.cutX((y0 + y1) / 2.0F), cutInset);
            if (slice.size() >= 3) placed(slice, normal, side, split, (y0 + y1) / 2.0F, into, color);
        }
    }

    /**
     * The part of {@code polygon} in the half {@code side} of a tear at x = {@code edge}; or, a polygon of
     * the cut itself ({@code cutInset} not NaN), laid on the tear, that far inside the half.
     */
    private static List<float[]> onEdge(List<float[]> polygon, float side, float edge, float cutInset) {
        if (Float.isNaN(cutInset)) return clip(polygon, side, edge);
        List<float[]> laid = new ArrayList<>(polygon.size());
        for (float[] c : polygon) laid.add(new float[] {edge + side * cutInset, c[1], c[2], c[3], c[4]});
        return laid;
    }

    private static void placed(List<float[]> polygon, Vector3f normal, float side, SplitPose split, float middleY, List<TornMesh.Quad> into,
                               int color) {
        List<float[]> moved = new ArrayList<>(polygon.size());
        Vector3f at = new Vector3f();
        for (float[] c : polygon) {
            split.place(side, c[0], c[1], c[2], at);
            moved.add(new float[] {at.x, at.y, at.z, c[3], c[4]});
        }
        Vector3f turned = SplitPose.turned(split.turn(side, middleY), normal.x, normal.y, normal.z, new Vector3f());
        emit(moved, turned, into, color);
    }

    // --- The cut ---

    /** The inside of the half {@code side} of the head: what was in the skull, and the skull's bone around it. */
    private void cutHead(Box box, float side, SplitPose split, @Nullable float[] noGoreUv) {
        float bottom = Math.min(box.maxY, split.hinge());
        if (bottom <= box.minY) return;
        float bone = SKULL_BONE;
        if (gore) {
            cutRect(side, split, box.minY + bone, bottom, box.minZ + bone, box.maxZ - bone, GoreMaterial.FLESH_DARK, -1);
            cutRect(side, split, box.minY, Math.min(bottom, box.minY + bone), box.minZ, box.maxZ, GoreMaterial.BONE, -1);
            cutRect(side, split, box.minY + bone, bottom, box.minZ, box.minZ + bone, GoreMaterial.BONE, -1);
            cutRect(side, split, box.minY + bone, bottom, box.maxZ - bone, box.maxZ, GoreMaterial.BONE, -1);
        } else if (noGoreUv != null) {
            cutRect(side, split, box.minY, bottom, box.minZ, box.maxZ, noGoreUv, GoreFaces.grey(NO_GORE_SHADE));
        }
    }

    /** The inside of the half {@code side} of the torso: flesh, and the spine cut down its middle near the back. */
    private void cutTorso(Box box, float side, SplitPose split, @Nullable float[] noGoreUv, BodyKind kind) {
        float bottom = Math.min(box.maxY, split.hinge());
        if (bottom <= box.minY) return;
        float spineBack = box.maxZ - SPINE_BACK;
        float spineFront = spineBack - SPINE_DEPTH;
        if (kind == BodyKind.WOOD) {
            // No spine: the cut is all of one stuff.
            cutFlesh(side, split, box.minY, bottom, box.minZ, box.maxZ, noGoreUv);
            return;
        }
        // Side by side, never over one another (they would flicker): the flesh in front of the spine and
        // behind it, the spine's vertebrae and discs either side of the cord down its middle.
        cutFlesh(side, split, box.minY, bottom, box.minZ, spineFront, noGoreUv);
        cutFlesh(side, split, box.minY, bottom, spineBack, box.maxZ, noGoreUv);
        float middle = (spineFront + spineBack) / 2.0F;
        float cordFront = middle - CORD / 2.0F;
        float cordBack = middle + CORD / 2.0F;
        float pitch = LimbTuning.SPINE_PITCH;
        for (float y = box.minY; y < bottom; y += pitch) {
            float discTop = Math.min(bottom, y + pitch * (1.0F - DISC_SHARE));
            float next = Math.min(bottom, y + pitch);
            for (float[] z : new float[][] {{spineFront, cordFront}, {cordBack, spineBack}}) {
                if (gore) {
                    cutRect(side, split, y, discTop, z[0], z[1], GoreMaterial.VERTEBRA, -1);
                    if (next > discTop) cutRect(side, split, discTop, next, z[0], z[1], GoreMaterial.DISC, -1);
                } else if (noGoreUv != null) {
                    cutRect(side, split, y, next, z[0], z[1], noGoreUv, GoreFaces.grey(NO_GORE_BONE_SHADE));
                }
            }
        }
        if (gore) cutRect(side, split, box.minY, bottom, cordFront, cordBack, GoreMaterial.MARROW, -1);
        else if (noGoreUv != null) cutRect(side, split, box.minY, bottom, cordFront, cordBack, noGoreUv, GoreFaces.grey(NO_GORE_BONE_SHADE));
    }

    /** Flesh across the cut (the body's own texels darkened, without gore). */
    private void cutFlesh(float side, SplitPose split, float y0, float y1, float z0, float z1, @Nullable float[] noGoreUv) {
        if (gore) cutRect(side, split, y0, y1, z0, z1, GoreMaterial.FLESH, -1);
        else if (noGoreUv != null) cutRect(side, split, y0, y1, z0, z1, noGoreUv, GoreFaces.grey(NO_GORE_SHADE));
    }

    /** A rectangle of the cut in a gore tile, mapped onto it from its corners (no repeat: each piece is small). */
    private void cutRect(float side, SplitPose split, float y0, float y1, float z0, float z1, GoreMaterial material, int color) {
        float u0 = material.u() / GoreMaterial.TEXTURE_SIZE;
        float u1 = (material.u() + material.width()) / GoreMaterial.TEXTURE_SIZE;
        float v0 = material.v() / GoreMaterial.TEXTURE_SIZE;
        float v1 = (material.v() + material.height()) / GoreMaterial.TEXTURE_SIZE;
        cutRect(side, split, y0, y1, z0, z1, new float[] {u0, v0, u1, v1}, color);
    }

    /**
     * A rectangle of the cut, on the torn edge seen from the other half, its texture spanning {@code uv}
     * (u0, v0, u1, v1); with the steps between the edge's teeth, which would show inside the body otherwise.
     */
    private void cutRect(float side, SplitPose split, float y0, float y1, float z0, float z1, float[] uv, int color) {
        float inset = CUT_INSET;
        if (y1 - y0 < 1.0E-4F || z1 - z0 < 1.0E-4F) return;
        List<float[]> rect = new ArrayList<>(4);
        rect.add(new float[] {0.0F, y0, z0, uv[0], uv[1]});
        rect.add(new float[] {0.0F, y1, z0, uv[0], uv[3]});
        rect.add(new float[] {0.0F, y1, z1, uv[2], uv[3]});
        rect.add(new float[] {0.0F, y0, z1, uv[2], uv[1]});
        bent(rect, new Vector3f(-side, 0.0F, 0.0F), side, split, cut, color, inset);
        int first = Mth.floor((y0 - SplitPose.TOP) / SLICE) + 1;
        for (int k = first; SplitPose.TOP + k * SLICE < Math.min(y1, split.hinge()) - 1.0E-4F; k++) {
            float y = SplitPose.TOP + k * SLICE;
            float above = split.cutX(y - SLICE / 2.0F) + side * inset;
            float below = split.cutX(y + SLICE / 2.0F) + side * inset;
            if (Math.abs(above - below) < 1.0E-3F) continue;
            List<float[]> step = new ArrayList<>(4);
            step.add(new float[] {above, y, z0, uv[0], uv[1]});
            step.add(new float[] {below, y, z0, uv[2], uv[1]});
            step.add(new float[] {below, y, z1, uv[2], uv[3]});
            step.add(new float[] {above, y, z1, uv[0], uv[3]});
            placed(step, new Vector3f(0.0F, Math.signum(side * (below - above)), 0.0F), side, split, y, cut, color);
        }
    }

    // --- The strands ---

    /**
     * The strands of flesh across the tear ({@link SplitPose#strands}): stretched thin between the halves
     * while they hold, two ends hanging from either half once snapped.
     */
    private void strands(SplitPose split) {
        GoreMaterial material = GoreMaterial.SINEW;
        float[] uv = {material.u() / GoreMaterial.TEXTURE_SIZE, material.v() / GoreMaterial.TEXTURE_SIZE,
                (material.u() + material.width()) / GoreMaterial.TEXTURE_SIZE, (material.v() + material.height()) / GoreMaterial.TEXTURE_SIZE};
        for (SplitPose.Strand strand : split.strands()) {
            if (!split.reaches(strand)) continue;
            float edge = split.cutX(strand.y());
            Vector3f left = split.place(1.0F, edge, strand.y(), strand.z(), new Vector3f());
            Vector3f right = split.place(-1.0F, edge, strand.y(), strand.z(), new Vector3f());
            float gap = left.distance(right);
            if (gap < 1.0E-3F) continue;
            if (gap < strand.snapsAt()) {
                // Thinner as it stretches.
                ribbon(left, right, strand.width() * (1.0F - STRAND_THINNING * gap / strand.snapsAt()), uv);
            } else {
                float end = Math.min(STRAND_END * strand.snapsAt(), gap / 2.0F);
                for (Vector3f[] ends : new Vector3f[][] {{left, right}, {right, left}}) {
                    Vector3f from = ends[0];
                    Vector3f to = new Vector3f(ends[1]).sub(from).normalize().mul(end).add(from).add(0.0F, STRAND_DROOP * end, 0.0F);
                    ribbon(from, to, strand.width() * STRAND_END_WIDTH, uv);
                }
            }
        }
    }

    /** A strand from {@code a} to {@code b}, {@code width} thick: two crossed quads, so that it has some body from anywhere. */
    private void ribbon(Vector3f a, Vector3f b, float width, float[] uv) {
        Vector3f along = new Vector3f(b).sub(a);
        Vector3f across = new Vector3f(along).cross(0.0F, 0.0F, 1.0F);
        if (across.lengthSquared() < 1.0E-6F) across.set(0.0F, 1.0F, 0.0F);
        across.normalize().mul(width / 2.0F);
        Vector3f deep = new Vector3f(along).cross(across).normalize().mul(width / 2.0F);
        for (Vector3f offset : new Vector3f[] {across, deep}) {
            List<float[]> quad = new ArrayList<>(4);
            quad.add(new float[] {a.x - offset.x, a.y - offset.y, a.z - offset.z, uv[0], uv[1]});
            quad.add(new float[] {b.x - offset.x, b.y - offset.y, b.z - offset.z, uv[2], uv[1]});
            quad.add(new float[] {b.x + offset.x, b.y + offset.y, b.z + offset.z, uv[2], uv[3]});
            quad.add(new float[] {a.x + offset.x, a.y + offset.y, a.z + offset.z, uv[0], uv[3]});
            emit(quad, new Vector3f(offset).cross(along).normalize(), cut, -1);
        }
    }

    // --- Geometry ---

    /** The corners of {@code face} in the body's model pixels: x, y, z, u, v. */
    private static List<float[]> corners(ModelFace face, Matrix4f matrix) {
        List<float[]> corners = new ArrayList<>(face.corners().length);
        Vector3f at = new Vector3f();
        for (float[] c : face.corners()) {
            matrix.transformPosition(c[0], c[1], c[2], at);
            corners.add(new float[] {at.x, at.y, at.z, c[3], c[4]});
        }
        return corners;
    }

    /** {@code polygon} clipped to the half {@code side} of a cut at x = {@code edge} (side × (x - edge) ≥ 0), texture coordinates along. */
    private static List<float[]> clip(List<float[]> polygon, float side, float edge) {
        return clipped(polygon, c -> side * (c[0] - edge));
    }

    /** {@code polygon} clipped to the heights {@code y0} to {@code y1}. */
    private static List<float[]> slab(List<float[]> polygon, float y0, float y1) {
        return clipped(clipped(polygon, c -> c[1] - y0), c -> y1 - c[1]);
    }

    private interface Plane {
        float distance(float[] corner);
    }

    /** One plane of Sutherland and Hodgman's clipping: what is on its positive side. */
    private static List<float[]> clipped(List<float[]> polygon, Plane plane) {
        List<float[]> out = new ArrayList<>(polygon.size() + 2);
        int n = polygon.size();
        for (int i = 0; i < n; i++) {
            float[] a = polygon.get(i);
            float[] b = polygon.get((i + 1) % n);
            float da = plane.distance(a);
            float db = plane.distance(b);
            if (da >= 0.0F) out.add(a);
            if (da >= 0.0F != db >= 0.0F) {
                float t = da / (da - db);
                float[] c = new float[5];
                for (int k = 0; k < 5; k++) c[k] = a[k] + (b[k] - a[k]) * t;
                out.add(c);
            }
        }
        return out;
    }

    /** A convex polygon as quads (a fan of triangles, each a quad with its last corner twice), as the entity render types draw them. */
    private static void emit(List<float[]> polygon, Vector3f normal, List<TornMesh.Quad> into, int color) {
        for (int i = 1; i + 1 < polygon.size(); i++) {
            float[] last = polygon.get(i + 1);
            into.add(new TornMesh.Quad(new float[][] {polygon.get(0), polygon.get(i), last, last}, new Vector3f(normal), color));
        }
    }

    /** {@code part}'s own turn and place, as {@code ModelPart.translateAndRotate} does, in pixels, applied to {@code matrix}. */
    private static Matrix4f transform(ModelPart part, Matrix4f matrix) {
        matrix.translate(part.x, part.y, part.z);
        if (part.xRot != 0.0F || part.yRot != 0.0F || part.zRot != 0.0F) matrix.rotateZYX(part.zRot, part.yRot, part.xRot);
        if (part.xScale != 1.0F || part.yScale != 1.0F || part.zScale != 1.0F) matrix.scale(part.xScale, part.yScale, part.zScale);
        return matrix;
    }

    /** The texture coordinates of a single texel in the middle of a face: a cut without gore is that colour, darkened. */
    private static float[] middleUv(List<float[]> corners) {
        float u = 0.0F;
        float v = 0.0F;
        for (float[] c : corners) {
            u += c[3] / corners.size();
            v += c[4] / corners.size();
        }
        return new float[] {u, v, u, v};
    }

    /** A box's extent in the body's model pixels (its first box, as posed). */
    private record Box(float minY, float maxY, float minZ, float maxZ) {}

    @Nullable
    private static Box box(ModelPart part, Matrix4f root) {
        List<ModelPart.Cube> cubes = ModelGeometry.cubes(part);
        if (cubes.isEmpty()) return null;
        Matrix4f matrix = transform(part, new Matrix4f(root));
        float minY = Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        float minZ = Float.MAX_VALUE;
        float maxZ = -Float.MAX_VALUE;
        Vector3f at = new Vector3f();
        for (ModelFace face : ModelGeometry.faces(cubes.get(0))) {
            for (float[] c : face.corners()) {
                matrix.transformPosition(c[0], c[1], c[2], at);
                minY = Math.min(minY, at.y);
                maxY = Math.max(maxY, at.y);
                minZ = Math.min(minZ, at.z);
                maxZ = Math.max(maxZ, at.z);
            }
        }
        return new Box(minY, maxY, minZ, maxZ);
    }
}
