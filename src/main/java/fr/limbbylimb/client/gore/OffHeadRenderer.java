package fr.limbbylimb.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.limbbylimb.client.grab.GrabScene;
import fr.limbbylimb.client.grab.HeadTear;
import fr.limbbylimb.client.render.DrawTarget;
import fr.limbbylimb.client.render.Poses;
import fr.limbbylimb.limb.BodyKind;
import fr.limbbylimb.limb.Limb;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * A head without a spine, torn off and still in the hands that tore it off: an iron golem's ({@link GrabScene#offHead}) or a
 * spider's ({@link SpiderGore}), as the piece it will be once thrown ({@link SeveredLimbDrawing}), the shreds of its neck under it.
 * Drawn with the body's stumps.
 */
public final class OffHeadRenderer {

    private OffHeadRenderer() {}

    /** Draws {@code head}, torn off {@code body} by {@code tear}. */
    public static void draw(StumpRenderer.Body body, HeadTear tear, GrabScene.OffHead head, PoseStack poseStack, DrawTarget target) {
        BodyKind kind = body.shape().kind();
        BloodLook blood = BloodLook.of(kind);
        TornMesh mesh = TornMesh.of(Limb.HEAD, body.shape(), body.seed(), TornMesh.Part.SEVERED, body.gore());
        RenderType skin = RenderType.entityTranslucent(body.texture());
        RenderType wound = RenderType.entityCutoutNoCull(blood.gore());
        poseStack.pushPose();
        if (body.root() != null) body.root().translateAndRotate(poseStack);
        Vector3fc neck = head.neck();
        poseStack.translate(neck.x() / 16.0F, neck.y() / 16.0F, neck.z() / 16.0F);
        Quaternionf turn = new Quaternionf(head.turn());
        Poses.rotate(poseStack, turn);
        GoreQuads.drawClosed(target, poseStack, skin, mesh.quads(TornMesh.Layer.SKIN), body.light(), body.overlay());
        if (kind == BodyKind.CHITIN) SpiderGore.eyes(body.shape(), poseStack, target, body.light(), body.overlay());
        GoreQuads.drawClosed(target, poseStack, wound, mesh.quads(TornMesh.Layer.BREAK), body.light(), body.overlay());
        Embers.draw(target, poseStack, mesh, false, body.light(), body.overlay());
        ClientLevel level = Minecraft.getInstance().level;
        if (body.gore()) {
            GoreQuads.drawClosed(target, poseStack, wound, mesh.quads(TornMesh.Layer.GORE), body.light(), body.overlay());
            if (level != null) {
                Vector3f down = turn.conjugate().transform(new Vector3f(0.0F, 1.0F, 0.0F));
                StrandRenderer.draw(target, poseStack, blood, mesh.strands(), new StrandRenderer.Sway(down, new Vector3f(), StumpRenderer.time(level), Float.NaN),
                        GoreQuads.UNTINTED, body.light(), body.overlay());
            }
        }
        // Iron's are its own, whatever the gore setting; without gore, soft ones are in the skin's colours.
        GoreQuads.draw(target, poseStack, body.gore() || !kind.isSoft() ? wound : skin,
                NeckTearRenderer.shredsUnderHead(tear, body.shape(), body.seed(), body.gore()), body.light(), body.overlay());
        poseStack.popPose();
    }
}
