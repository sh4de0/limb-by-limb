package fr.limbbylimb.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.limbbylimb.client.grab.GrabScene;
import fr.limbbylimb.client.render.DrawTarget;
import fr.limbbylimb.client.render.Poses;
import fr.limbbylimb.limb.Limb;
import net.minecraft.client.renderer.RenderType;
import org.joml.Quaternionf;
import org.joml.Vector3fc;

/**
 * A head without a spine, torn off and still in the hands that tore it off ({@link GrabScene#offHead}): an iron golem's, as it will
 * be drawn once thrown ({@link SeveredLimbDrawing}). Drawn with the body's stumps, by each generation's {@code Stumps}.
 */
public final class OffHeadRenderer {

    private OffHeadRenderer() {}

    public static void draw(StumpRenderer.Body body, GrabScene.OffHead head, PoseStack poseStack, DrawTarget target) {
        TornMesh mesh = TornMesh.of(Limb.HEAD, body.shape(), body.seed(), TornMesh.Part.SEVERED, body.gore());
        poseStack.pushPose();
        if (body.root() != null) body.root().translateAndRotate(poseStack);
        Vector3fc neck = head.neck();
        poseStack.translate(neck.x() / 16.0F, neck.y() / 16.0F, neck.z() / 16.0F);
        Poses.rotate(poseStack, new Quaternionf(head.turn()));
        GoreQuads.drawClosed(target, poseStack, RenderType.entityTranslucent(body.texture()), mesh.quads(TornMesh.Layer.SKIN), body.light(), body.overlay());
        GoreQuads.drawClosed(target, poseStack, RenderType.entityCutoutNoCull(GoreMaterial.TEXTURE), mesh.quads(TornMesh.Layer.BREAK), body.light(), body.overlay());
        Embers.draw(target, poseStack, mesh, false, body.light(), body.overlay());
        poseStack.popPose();
    }
}
