package fr.limbbylimb.client.gore.mc26;

import fr.limbbylimb.client.gore.BodyShape;
import fr.limbbylimb.client.gore.TornMesh;
import fr.limbbylimb.client.mob.mc26.MobParts;
import fr.limbbylimb.limb.Limb;
import fr.limbbylimb.mixin.client.mc26.pose.ModelPartAccessor;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * A mob's {@link BodyShape}, read from its model (26.x): each limb's first box and where it is in the
 * texture ({@link CubeSkin}), the head's box, the torso's width, and the whole head as drawn (every box
 * of the head and its children: hat, nose, snout, ears), at rest. One per model, kept as long as the
 * model (the renderers', remade when the resources reload).
 */
public final class ModelShapes {

    private static final Map<Model<?>, BodyShape> SHAPES = new WeakHashMap<>();
    /** Models that have no shape (a limb without a box): not read again. */
    private static final Map<Model<?>, Boolean> SHAPELESS = new WeakHashMap<>();

    private ModelShapes() {}

    /** The shape of {@code model}, whose parts are {@code parts}; null if a part has no box to cut. */
    @Nullable
    public static BodyShape of(Model<?> model, MobParts parts) {
        BodyShape shape = SHAPES.get(model);
        if (shape != null || SHAPELESS.containsKey(model)) return shape;
        shape = read(parts);
        if (shape == null) SHAPELESS.put(model, true);
        else SHAPES.put(model, shape);
        return shape;
    }

    @Nullable
    private static BodyShape read(MobParts parts) {
        Map<Limb, BodyShape.LimbBox> limbs = new EnumMap<>(Limb.class);
        for (Limb limb : Limb.LIMBS) {
            ModelPart.Cube cube = firstCube(parts.part(limb));
            if (cube == null) return null;
            limbs.put(limb, new BodyShape.LimbBox(cube.minX, cube.maxX, cube.minZ, cube.maxZ, cube.minY, cube.maxY, CubeSkin.of(cube), null));
        }
        ModelPart.Cube head = firstCube(parts.head());
        ModelPart.Cube body = firstCube(parts.body());
        if (head == null || body == null) return null;
        List<TornMesh.Quad> headModel = new ArrayList<>();
        addQuads(parts.head(), new Matrix4f(), headModel);
        return new BodyShape(limbs, CubeSkin.of(head), null, headModel, Math.max(Math.abs(body.minX), Math.abs(body.maxX)));
    }

    @Nullable
    private static ModelPart.Cube firstCube(ModelPart part) {
        List<ModelPart.Cube> cubes = ((ModelPartAccessor) (Object) part).limbbylimb$cubes();
        return cubes.isEmpty() ? null : cubes.get(0);
    }

    /** Every face of {@code part}'s boxes and its visible children's, placed by {@code matrix} (model pixels). */
    private static void addQuads(ModelPart part, Matrix4f matrix, List<TornMesh.Quad> into) {
        Matrix3f normals = new Matrix3f(matrix).invert().transpose();
        for (ModelPart.Cube cube : ((ModelPartAccessor) (Object) part).limbbylimb$cubes()) {
            for (ModelPart.Polygon polygon : cube.polygons) {
                ModelPart.Vertex[] vertices = polygon.vertices();
                if (vertices.length != 4) continue;
                float[][] corners = new float[4][];
                for (int i = 0; i < 4; i++) {
                    Vector3f at = matrix.transformPosition(vertices[i].x(), vertices[i].y(), vertices[i].z(), new Vector3f());
                    corners[i] = new float[] {at.x, at.y, at.z, vertices[i].u(), vertices[i].v()};
                }
                Vector3f normal = normals.transform(new Vector3f(polygon.normal())).normalize();
                into.add(new TornMesh.Quad(corners, normal, 0xFFFFFFFF));
            }
        }
        for (ModelPart child : ((ModelPartAccessor) (Object) part).limbbylimb$children().values()) {
            if (!child.visible || child.skipDraw) continue;
            Matrix4f placed = new Matrix4f(matrix).translate(child.x, child.y, child.z)
                    .rotateZYX(child.zRot, child.yRot, child.xRot)
                    .scale(child.xScale, child.yScale, child.zScale);
            addQuads(child, placed, into);
        }
    }
}
