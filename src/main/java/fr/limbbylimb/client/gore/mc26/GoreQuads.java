package fr.limbbylimb.client.gore.mc26;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.limbbylimb.client.gore.TornMesh;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/** Submits the quads of a {@link TornMesh} (26.x), in model pixels, as the pose stack places them. */
final class GoreQuads {

    private GoreQuads() {}

    static void submit(SubmitNodeCollector collector, PoseStack poseStack, RenderType renderType, List<TornMesh.Quad> quads,
                       int light, int overlay) {
        if (quads.isEmpty()) return;
        collector.submitCustomGeometry(poseStack, renderType, (pose, buffer) -> emit(quads, pose, buffer, light, overlay));
    }

    private static void emit(List<TornMesh.Quad> quads, PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay) {
        Matrix4f matrix = pose.pose();
        Vector3f position = new Vector3f();
        Vector3f normal = new Vector3f();
        for (TornMesh.Quad quad : quads) {
            pose.transformNormal(quad.normal(), normal);
            for (float[] corner : quad.corners()) {
                matrix.transformPosition(corner[0] / 16.0F, corner[1] / 16.0F, corner[2] / 16.0F, position);
                buffer.addVertex(position.x, position.y, position.z, quad.color(), corner[3], corner[4], overlay, light,
                        normal.x, normal.y, normal.z);
            }
        }
    }
}
