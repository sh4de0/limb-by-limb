package fr.limbbylimb.client.gore.mc26;

import fr.limbbylimb.client.gore.SkinMap;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;

/**
 * Where a model's box is in its texture (26.x), read from the box itself: each face's corners carry
 * their texture coordinates, which a point anywhere on the face is interpolated from. So it holds for any
 * texture size, mirrored boxes and boxes grown past their texels (an outer layer). The texture's size,
 * which a box does not keep, is the power of two its faces' texel density gives. Built by
 * {@link ModelShapes}.
 */
final class CubeSkin implements SkinMap {

    private final float minX;
    private final float minY;
    private final float minZ;
    private final float maxX;
    private final float maxY;
    private final float maxZ;
    private final float textureWidth;
    private final float textureHeight;
    /** Per face ({@link Direction#ordinal}): u then v, each as texels at the origin and per pixel along x, y and z; null if the box has no such face. */
    private final float[][] faces = new float[6][];

    private CubeSkin(ModelPart.Cube cube) {
        minX = cube.minX;
        minY = cube.minY;
        minZ = cube.minZ;
        maxX = cube.maxX;
        maxY = cube.maxY;
        maxZ = cube.maxZ;
        textureWidth = textureSize(cube, 0);
        textureHeight = textureSize(cube, 1);
        for (ModelPart.Polygon polygon : cube.polygons) {
            Direction direction = facing(polygon);
            if (direction != null) faces[direction.ordinal()] = gradients(polygon);
        }
    }

    static CubeSkin of(ModelPart.Cube cube) {
        return new CubeSkin(cube);
    }

    /** Which face of the box {@code polygon} is, by the plane its corners lie in (y down: {@code DOWN} is at the box's least y, as vanilla's box names them). */
    private Direction facing(ModelPart.Polygon polygon) {
        ModelPart.Vertex[] v = polygon.vertices();
        if (v.length < 3) return null;
        if (same(v, 0)) return Math.abs(v[0].x() - minX) < Math.abs(v[0].x() - maxX) ? Direction.WEST : Direction.EAST;
        if (same(v, 1)) return Math.abs(v[0].y() - minY) < Math.abs(v[0].y() - maxY) ? Direction.DOWN : Direction.UP;
        if (same(v, 2)) return Math.abs(v[0].z() - minZ) < Math.abs(v[0].z() - maxZ) ? Direction.NORTH : Direction.SOUTH;
        return null;
    }

    private static boolean same(ModelPart.Vertex[] vertices, int axis) {
        for (ModelPart.Vertex vertex : vertices) if (Math.abs(coordinate(vertex, axis) - coordinate(vertices[0], axis)) > 1.0E-4F) return false;
        return true;
    }

    /** The face's texels as affine functions of x, y, z: from its first corner along its two edges. */
    private float[] gradients(ModelPart.Polygon polygon) {
        ModelPart.Vertex[] v = polygon.vertices();
        float[] result = new float[8];
        float[] gradientU = new float[3];
        float[] gradientV = new float[3];
        for (ModelPart.Vertex other : new ModelPart.Vertex[] {v[1], v[v.length - 1]}) {
            for (int axis = 0; axis < 3; axis++) {
                float along = coordinate(other, axis) - coordinate(v[0], axis);
                if (Math.abs(along) < 1.0E-5F) continue;
                gradientU[axis] = (other.u() - v[0].u()) * textureWidth / along;
                gradientV[axis] = (other.v() - v[0].v()) * textureHeight / along;
            }
        }
        result[0] = v[0].u() * textureWidth - gradientU[0] * v[0].x() - gradientU[1] * v[0].y() - gradientU[2] * v[0].z();
        result[4] = v[0].v() * textureHeight - gradientV[0] * v[0].x() - gradientV[1] * v[0].y() - gradientV[2] * v[0].z();
        System.arraycopy(gradientU, 0, result, 1, 3);
        System.arraycopy(gradientV, 0, result, 5, 3);
        return result;
    }

    /**
     * The texture's width ({@code uv} 0) or height (1), in texels: the longest edge's extent in pixels
     * over its extent in texture coordinates, a texel a pixel, rounded to a power of two (a grown box's
     * faces are a little bigger than their texels, the least so on its longest edge).
     */
    private static float textureSize(ModelPart.Cube cube, int uv) {
        float longest = 0.0F;
        float size = 64.0F;
        for (ModelPart.Polygon polygon : cube.polygons) {
            ModelPart.Vertex[] v = polygon.vertices();
            for (int i = 0; i < v.length; i++) {
                ModelPart.Vertex a = v[i];
                ModelPart.Vertex b = v[(i + 1) % v.length];
                float texture = Math.abs(uv == 0 ? b.u() - a.u() : b.v() - a.v());
                if (texture <= longest) continue;
                longest = texture;
                size = (float) Math.sqrt(square(b.x() - a.x()) + square(b.y() - a.y()) + square(b.z() - a.z())) / texture;
            }
        }
        if (size < 1.0F) return 64.0F;
        return (float) Math.pow(2.0, Math.round(Math.log(size) / Math.log(2.0)));
    }

    private static float square(float value) {
        return value * value;
    }

    private static float coordinate(ModelPart.Vertex vertex, int axis) {
        return switch (axis) {
            case 0 -> vertex.x();
            case 1 -> vertex.y();
            default -> vertex.z();
        };
    }

    @Override
    public float[] uv(Direction direction, float x, float y, float z) {
        float[] face = faces[direction.ordinal()];
        if (face == null) face = firstFace();
        return new float[] {face[0] + face[1] * x + face[2] * y + face[3] * z, face[4] + face[5] * x + face[6] * y + face[7] * z};
    }

    /** A box without the face asked for (a flat one) shows another's texels. */
    private float[] firstFace() {
        for (float[] face : faces) if (face != null) return face;
        return new float[8];
    }

    @Override
    public float minX() {
        return minX;
    }

    @Override
    public float minY() {
        return minY;
    }

    @Override
    public float minZ() {
        return minZ;
    }

    @Override
    public float maxX() {
        return maxX;
    }

    @Override
    public float maxY() {
        return maxY;
    }

    @Override
    public float maxZ() {
        return maxZ;
    }

    @Override
    public float textureWidth() {
        return textureWidth;
    }

    @Override
    public float textureHeight() {
        return textureHeight;
    }
}
