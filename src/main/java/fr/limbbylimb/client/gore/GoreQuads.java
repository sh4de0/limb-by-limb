package fr.limbbylimb.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.limbbylimb.client.render.DrawTarget;
import fr.limbbylimb.client.render.Vertices;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/** Draws the quads of a {@link TornMesh}, in model pixels, as the pose stack places them. */
final class GoreQuads {

    private GoreQuads() {}

    static void draw(DrawTarget target, PoseStack poseStack, RenderType renderType, List<TornMesh.Quad> quads, int light, int overlay) {
        if (quads.isEmpty()) return;
        target.draw(poseStack, renderType, (pose, buffer) -> emit(quads, pose, buffer, light, overlay, -1));
    }

    /** Emits {@code quads} into {@code buffer}, their colours multiplied by {@code tint} (ARGB). */
    static void emit(List<TornMesh.Quad> quads, PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int tint) {
        Matrix4f matrix = pose.pose();
        Vector3f position = new Vector3f();
        Vector3f normal = new Vector3f();
        for (TornMesh.Quad quad : quads) {
            Vertices.normal(pose, quad.normal(), normal);
            int color = tint == -1 ? quad.color() : quad.color() == -1 ? tint : multiplied(quad.color(), tint);
            for (float[] corner : quad.corners()) {
                matrix.transformPosition(corner[0] / 16.0F, corner[1] / 16.0F, corner[2] / 16.0F, position);
                Vertices.put(buffer, position.x, position.y, position.z, color, corner[3], corner[4], overlay, light,
                        normal.x, normal.y, normal.z);
            }
        }
    }

    private static int multiplied(int a, int b) {
        int color = 0;
        for (int shift = 0; shift < 32; shift += 8) color |= (a >>> shift & 0xFF) * (b >>> shift & 0xFF) / 255 << shift;
        return color;
    }
}
