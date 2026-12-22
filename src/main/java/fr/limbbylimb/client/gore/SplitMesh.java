package fr.limbbylimb.client.gore;

import fr.limbbylimb.client.grab.SplitPose;
import fr.limbbylimb.client.render.ModelFace;
import fr.limbbylimb.limb.Limb;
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
 * included, each slice cut on the torn edge there; flaps of skin and cloth peel off that edge. Inside
 * each half shows what was in the body ({@link SplitRelief}); strands of tissue join the halves until they
 * snap ({@link SplitStrandMesh}), a web of it where the tear is; without gore, or for a body that does not
 * bleed, the inside is in the body's own texels, darkened, and nothing joins the halves. One half with its
 * limbs ({@link #half}): what lies on the ground once the body is gone ({@link SplitRemains}). Built anew
 * each frame: a pure function of the parts and the pose.
 */
final class SplitMesh {

    /** The slices the faces are cut into above the end of the crack (pixels): enough for the bend to look round. */
    private static final float SLICE = SplitPose.STEP;
    /** A box wider than the body's own by this much (pixels) is clothes over it: torn on an edge of its own. */
    private static final float CLOTH_WIDER = 0.2F;

    /** The edge a surface is torn on. */
    private enum Edge { SKIN, CLOTH }

    /** The inside of the skin's flaps, without gore. */
    private static final float NO_GORE_SHADE = 0.42F;
    private static final int WEB_LAYERS = 4;

    /** Both halves, for {@link #of}. */
    static final float BOTH = 0.0F;

    final List<TornMesh.Quad> skin = new ArrayList<>();
    /** The halves this mesh is made of: both, or one ({@link #half}). */
    private float[] sides;
    final List<TornMesh.Quad> cut = new ArrayList<>();
    /** The relief of the inside, in the texture of {@link #cut}: wound outwards, seen from its front only. */
    final List<TornMesh.Quad> relief = new ArrayList<>();
    /** What hangs from the stumps of lost limbs, and the pale break of a bone or a stick: in the gore texture, whatever {@link #gore}. */
    final List<TornMesh.Quad> loose = new ArrayList<>();
    /** The width of the main box of the head or torso being cut: what is wider is clothes over it. */
    private float bodyWidth = Float.NaN;
    /** Something worn, not the body: nothing peels off it. */
    private boolean worn;
    /** Whether {@link #cut} is in the gore texture (else in the body's). */
    final boolean gore;

    private SplitMesh(boolean gore) {
        this.gore = gore;
    }

    /** The lowest any of it goes (the largest y: model pixels, y down). */
    float lowest() {
        float lowest = -Float.MAX_VALUE;
        for (List<TornMesh.Quad> quads : List.of(skin, cut, relief)) {
            for (TornMesh.Quad quad : quads) for (float[] c : quad.corners()) lowest = Math.max(lowest, c[1]);
        }
        return lowest;
    }

    /** Its extent across the ground (model pixels): min x, max x, min z, max z. */
    float[] extent() {
        float[] extent = {Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE};
        for (List<TornMesh.Quad> quads : List.of(skin, cut, relief)) {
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

    /**
     * What a body wears over it ({@code layer}: armour, clothes), cut and bent with it; with the limbs' own
     * for one half ({@code side}), without for both ({@link #BOTH}).
     */
    static SplitMesh layer(SplitRenderer.Layer layer, SplitPose split, float side) {
        SplitMesh mesh = new SplitMesh(false);
        mesh.worn = true;
        mesh.sides = side == BOTH ? new float[] {1.0F, -1.0F} : new float[] {side};
        Matrix4f root = new Matrix4f();
        if (layer.root() != null) transform(layer.root(), root);
        for (ModelPart part : layer.headAndTorso()) mesh.split(part, root, split, null);
        if (side != BOTH) {
            for (ModelPart part : layer.limbs()) if (Math.signum(part.x) == side) mesh.rigid(part, root);
        }
        return mesh;
    }

    private static SplitMesh of(SplitRenderer.Body body, SplitPose split, float only) {
        SplitMesh mesh = new SplitMesh(body.gore() && body.kind().bleeds());
        mesh.sides = only == BOTH ? new float[] {1.0F, -1.0F} : new float[] {only};
        Matrix4f root = new Matrix4f();
        if (body.root() != null) transform(body.root(), root);
        float[] noGoreUv = null;
        for (List<ModelPart> parts : List.of(body.head(), body.torso())) {
            mesh.bodyWidth = Float.NaN;
            for (ModelPart part : parts) noGoreUv = mesh.split(part, root, split, noGoreUv);
        }
        SplitRelief.Box head = body.head().isEmpty() ? null : box(body.head().get(0), root);
        SplitRelief.Box torso = body.torso().isEmpty() ? null : box(body.torso().get(0), root);
        for (float side : mesh.sides) {
            for (SplitRelief.Box box : new SplitRelief.Box[] {head, torso}) {
                if (box == null || split.crack() <= box.minY()) continue;
                SplitRelief.place(SplitRelief.of(box, box == head, side, split, mesh.gore, body.kind(), noGoreUv), side, split, mesh.relief);
            }
        }
        if (mesh.gore) SplitStrandMesh.add(split, mesh.sides, mesh.cut);
        if (body.kind().bleeds() && only == BOTH && !split.isApart()) mesh.web(head, torso, split, noGoreUv);
        if (only != BOTH) {
            // The limbs of that half: on its side of the middle, where the split put them.
            for (ModelPart part : body.limbs()) if (Math.signum(part.x) == only) mesh.rigid(part, root);
        }
        mesh.cut.replaceAll(SplitMesh::facing);
        mesh.relief.replaceAll(SplitMesh::facing);
        // Already wound so; lit as if turned up, their normals do not tell which way they face.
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
            /*float turn = split.limbTurn(limb, part.getInitialPose().y());
            *///?} else {
            float turn = split.limbTurn(limb, part.getInitialPose().y);
            //?}
            float swing = GoreTuning.STUMP_SWING;
            Matrix4f matrix = new Matrix4f(root).translate(part.x, part.y, part.z)
                    .rotateZYX(turn + swing * (part.zRot - turn), swing * part.yRot, swing * part.xRot);
            Matrix3f normals = matrix.normal(new Matrix3f());
            TornMesh mesh = TornMesh.of(limb, stumps.shape(), stumps.seed(), TornMesh.Part.STUMP, gore);
            placeAll(mesh.quads(TornMesh.Layer.SKIN), matrix, normals, skin);
            if (stumps.showsOuterLayer().test(limb)) placeAll(mesh.quads(TornMesh.Layer.SLEEVE), matrix, normals, skin);
            placeAll(mesh.quads(TornMesh.Layer.BREAK), matrix, normals, loose);
            if (!gore) continue;
            placeAll(mesh.quads(TornMesh.Layer.GORE), matrix, normals, cut);
            // Hanging down the model, which is down to the ground the halves fall to as well; still: this is a function of the pose alone.
            Vector3f down = new Matrix3f(matrix).invert().transform(new Vector3f(0.0F, 1.0F, 0.0F)).normalize();
            List<TornMesh.Quad> hanging = new ArrayList<>();
            StrandRenderer.add(hanging, mesh.strands(), new StrandRenderer.Sway(down, new Vector3f(), 0.0F, Float.NaN), 1.0F);
            placeAll(hanging, matrix, normals, loose);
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
                float width = 0.0F;
                List<List<float[]>> faces = new ArrayList<>(6);
                List<Vector3f> facing = new ArrayList<>(6);
                for (ModelFace face : ModelGeometry.faces(cube)) {
                    List<float[]> corners = corners(face, matrix);
                    for (float[] c : corners) width = Math.max(width, Math.abs(c[0]));
                    faces.add(corners);
                    facing.add(normals.transform(new Vector3f(face.normal())).normalize());
                }
                if (noGoreUv == null) noGoreUv = middleUv(faces.get(0));
                if (Float.isNaN(bodyWidth)) bodyWidth = width;
                Edge edge = width > bodyWidth + CLOTH_WIDER ? Edge.CLOTH : Edge.SKIN;
                for (int i = 0; i < faces.size(); i++) {
                    for (float side : sides) bent(faces.get(i), facing.get(i), side, split, edge, noGoreUv);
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
     * The polygon {@code polygon}, its part in the half {@code side}: whole below the crack, cut at the
     * middle; above it cut into slices along the height, each cut on the torn {@code edge} there, each
     * corner placed by the bend and each slice's normal turned as its middle is, flaps of the front and
     * back faces peeling off the edge ({@link #flap}).
     */
    private void bent(List<float[]> polygon, Vector3f normal, float side, SplitPose split, Edge edge, float[] noGoreUv) {
        float top = Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;
        for (float[] c : polygon) {
            top = Math.min(top, c[1]);
            bottom = Math.max(bottom, c[1]);
        }
        // A face across the height (a box's top or bottom): in slices along its depth.
        if (bottom - top < 1.0E-4F) {
            across(polygon, normal, side, split, top);
            return;
        }
        float crack = split.crack();
        if (bottom > crack) {
            List<float[]> below = clip(slab(polygon, Math.max(top, crack), bottom), side, 0.0F);
            if (below.size() >= 3) placed(below, normal, side, split, (Math.max(top, crack) + bottom) / 2.0F, skin, -1);
        }
        boolean peels = !worn && Math.abs(normal.z) > 0.9F;
        // The slices on one grid for every face, so that each step of the torn edge is the same everywhere.
        float end = Math.min(bottom, crack);
        for (int k = Mth.floor((top - split.top()) / SLICE + 1.0E-3F); split.top() + k * SLICE < end - 1.0E-4F; k++) {
            float y0 = Math.max(top, split.top() + k * SLICE);
            float y1 = Math.min(end, split.top() + (k + 1) * SLICE);
            if (y1 - y0 < 1.0E-4F) continue;
            float middle = (y0 + y1) / 2.0F;
            float at = split.torn(middle) * (edge == Edge.CLOTH ? split.clothEdge(middle) : split.skinEdge(middle));
            List<float[]> slice = clip(slab(polygon, y0, y1), side, at);
            if (slice.size() < 3) continue;
            placed(slice, normal, side, split, middle, skin, -1);
            if (peels) flap(slice, normal, side, split, edge, at, k, y0, y1, noGoreUv);
        }
    }

    /** The top or bottom of a box, at height {@code y}: torn across from its front to its back, its ends on the front's and back's edges. */
    private void across(List<float[]> polygon, Vector3f normal, float side, SplitPose split, float y) {
        float front = Float.MAX_VALUE;
        float back = -Float.MAX_VALUE;
        for (float[] c : polygon) {
            front = Math.min(front, c[2]);
            back = Math.max(back, c[2]);
        }
        float torn = split.torn(y + SLICE / 2.0F);
        for (float z = front; z < back - 1.0E-4F; z += SLICE) {
            float z0 = z;
            float z1 = Math.min(back, z + SLICE);
            float at = torn * (z == front || z1 >= back - 1.0E-4F ? split.skinEdge(y + SLICE / 2.0F) : split.crownEdge((z0 + z1) / 2.0F));
            List<float[]> slice = clip(clipped(clipped(polygon, c -> c[2] - z0), c -> z1 - c[2]), side, at);
            if (slice.size() >= 3) placed(slice, normal, side, split, y, skin, -1);
        }
    }

    /**
     * The flap of skin (or cloth) peeling off the torn edge at step {@code step}, if there is one: what is
     * left of the edge's ragged tongues, in the texels next to it, curling outwards as the halves open; a
     * tongue spans a few steps, longest in its middle. The inside of the skin shows raw.
     */
    private void flap(List<float[]> slice, Vector3f normal, float side, SplitPose split, Edge edge, float at, int step, float y0, float y1,
                      float[] noGoreUv) {
        float middle = (y0 + y1) / 2.0F;
        float open = Mth.clamp((split.hinge() - middle) / SplitTuning.FLAP_OPENS, 0.0F, 1.0F);
        if (open <= 0.0F) return;
        int seed = split.seed() + 60 + (edge == Edge.CLOTH ? 5 : 0) + (side > 0.0F ? 1 : 0) + (normal.z > 0.0F ? 2 : 0);
        int tongue = Math.floorDiv(step, SplitTuning.FLAP_STEPS);
        float size = SplitPose.noise(seed, tongue);
        if (size < 0.0F) return;
        float across = (Math.floorMod(step, SplitTuning.FLAP_STEPS) + 0.5F) / SplitTuning.FLAP_STEPS;
        float length = (edge == Edge.CLOTH ? SplitTuning.CLOTH_FLAP_LENGTH : SplitTuning.FLAP_LENGTH) * (0.6F + 0.4F * size)
                * Mth.sin(Mth.PI * across) * (0.92F + 0.08F * SplitPose.noise(seed + 9, step)) * open;
        if (length < 0.15F) return;
        // The texels next to the edge, going back into the half.
        float[] near = null;
        float[] far = null;
        for (float[] c : slice) {
            if (near == null || side * c[0] < side * near[0]) near = c;
            if (far == null || side * c[0] > side * far[0]) far = c;
        }
        float reach = side * (far[0] - near[0]);
        if (reach < 0.5F) return;
        float[] row0 = near;
        float[] row1 = near;
        for (float[] c : slice) {
            if (Math.abs(c[0] - at) > 1.0E-3F) continue;
            if (c[1] < row0[1]) row0 = c;
            if (c[1] > row1[1]) row1 = c;
        }
        float perPixelU = (far[3] - near[3]) / reach;
        float perPixelV = Math.abs(far[1] - near[1]) < 1.0E-3F ? (far[4] - near[4]) / reach : 0.0F;
        Vector3f p0 = split.place(side, at, y0, near[2], new Vector3f());
        Vector3f p1 = split.place(side, at, y1, near[2], new Vector3f());
        float turn = split.turn(side, middle);
        Vector3f out = SplitPose.turned(turn, normal.x, normal.y, normal.z, new Vector3f());
        Vector3f over = SplitPose.turned(turn, -side, 0.0F, 0.0F, new Vector3f());
        for (int part = 0; part < 2; part++) {
            float curl = open * (part == 0 ? SplitTuning.FLAP_CURL : SplitTuning.FLAP_CURL_END);
            Vector3f along = new Vector3f(over).mul(Mth.cos(curl) * length / 2.0F).add(new Vector3f(out).mul(Mth.sin(curl) * length / 2.0F));
            Vector3f facing = new Vector3f(out).mul(Mth.cos(curl)).sub(new Vector3f(over).mul(Mth.sin(curl)));
            Vector3f q0 = new Vector3f(p0).add(along);
            Vector3f q1 = new Vector3f(p1).add(along);
            float from = part * length / 2.0F;
            float to = from + length / 2.0F;
            skin.add(new TornMesh.Quad(new float[][] {
                    {p0.x, p0.y, p0.z, row0[3] + perPixelU * from, row0[4] + perPixelV * from},
                    {p1.x, p1.y, p1.z, row1[3] + perPixelU * from, row1[4] + perPixelV * from},
                    {q1.x, q1.y, q1.z, row1[3] + perPixelU * to, row1[4] + perPixelV * to},
                    {q0.x, q0.y, q0.z, row0[3] + perPixelU * to, row0[4] + perPixelV * to}}, facing, -1));
            if (edge == Edge.SKIN) {
                Vector3f off = new Vector3f(facing).mul(-SplitTuning.FLAP_THICKNESS);
                float[] uv = gore ? texels(GoreMaterial.WOUND_EDGE, step * 3 + part * 2, step) : noGoreUv;
                cut.add(new TornMesh.Quad(new float[][] {
                        {p0.x + off.x, p0.y + off.y, p0.z + off.z, uv[0], uv[1]}, {p1.x + off.x, p1.y + off.y, p1.z + off.z, uv[0], uv[3]},
                        {q1.x + off.x, q1.y + off.y, q1.z + off.z, uv[2], uv[3]}, {q0.x + off.x, q0.y + off.y, q0.z + off.z, uv[2], uv[1]}},
                        new Vector3f(facing).negate(), gore ? -1 : GoreFaces.grey(NO_GORE_SHADE)));
            }
            p0 = q0;
            p1 = q1;
        }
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

    // --- The bottom of the tear ---

    /**
     * What still holds the halves together where the tear is: a web of flesh across it, from the end of
     * the crack up to where the halves are too far apart, ragged at its top, in a few layers from the front
     * to the back (without gore, a dark filling: nothing is seen through the crack).
     */
    private void web(SplitRelief.@Nullable Box head, SplitRelief.@Nullable Box torso, SplitPose split, float[] noGoreUv) {
        Vector3f left = new Vector3f();
        Vector3f right = new Vector3f();
        for (int layer = 0; layer < WEB_LAYERS; layer++) {
            for (int k = Mth.floor((split.crack() - split.top()) / SLICE); k >= 0; k--) {
                float y0 = split.top() + k * SLICE;
                float y1 = Math.min(y0 + SLICE, split.crack());
                SplitRelief.Box box = torso != null && y0 >= torso.minY() ? torso : head;
                if (box == null || y1 - y0 < 1.0E-4F || y0 < box.minY() || y0 >= box.maxY()) continue;
                float z = Mth.lerp((layer + 0.5F) / WEB_LAYERS, box.minZ(), box.maxZ());
                float x = split.torn(y0) * split.wander(y0);
                float gap = split.place(1.0F, x, y0, z, left).distance(split.place(-1.0F, x, y0, z, right));
                if (gap > SplitTuning.WEB_GAP * (1.0F + 0.6F * SplitPose.noise(split.seed() + 70 + layer, k))) break;
                Vector3f lowLeft = split.place(1.0F, x + 0.3F, y1, z, new Vector3f());
                Vector3f lowRight = split.place(-1.0F, x - 0.3F, y1, z, new Vector3f());
                split.place(1.0F, x + 0.3F, y0, z, left);
                split.place(-1.0F, x - 0.3F, y0, z, right);
                float[] uv = gore ? texels(GoreMaterial.FLESH_DARK, k * 3 + layer * 7, k) : noGoreUv;
                cut.add(new TornMesh.Quad(new float[][] {
                        {left.x, left.y, left.z, uv[0], uv[1]}, {lowLeft.x, lowLeft.y, lowLeft.z, uv[0], uv[3]},
                        {lowRight.x, lowRight.y, lowRight.z, uv[2], uv[3]}, {right.x, right.y, right.z, uv[2], uv[1]}},
                        new Vector3f(0.0F, 0.0F, layer * 2 < WEB_LAYERS ? -1.0F : 1.0F), gore ? -1 : GoreFaces.grey(NO_GORE_SHADE / 2.0F)));
            }
        }
    }

    /** Two texels of {@code material} by one, picked by {@code i} and {@code j}: u0, v0, u1, v1. */
    private static float[] texels(GoreMaterial material, int i, int j) {
        float u = material.u() + Math.floorMod(i, material.width() - 1);
        float v = material.v() + Math.floorMod(j, material.height());
        return new float[] {u / GoreMaterial.TEXTURE_SIZE, v / GoreMaterial.TEXTURE_SIZE, (u + 2.0F) / GoreMaterial.TEXTURE_SIZE,
                (v + 1.0F) / GoreMaterial.TEXTURE_SIZE};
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

    /** {@code quad} with its corners wound around its normal, as vanilla's: since 26.1, a face seen from the other way round is lit as its back. */
    private static TornMesh.Quad facing(TornMesh.Quad quad) {
        float[][] c = quad.corners();
        Vector3f across = new Vector3f(c[2][0] - c[0][0], c[2][1] - c[0][1], c[2][2] - c[0][2]);
        Vector3f down = new Vector3f(c[3][0] - c[1][0], c[3][1] - c[1][1], c[3][2] - c[1][2]);
        if (across.cross(down).dot(quad.normal()) >= 0.0F) return quad;
        return new TornMesh.Quad(new float[][] {c[3], c[2], c[1], c[0]}, quad.normal(), quad.color());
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

    /** The extent of {@code part}'s first box in the body's model pixels, as posed. */
    private static SplitRelief.@Nullable Box box(ModelPart part, Matrix4f root) {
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
        return new SplitRelief.Box(minY, maxY, minZ, maxZ);
    }
}
