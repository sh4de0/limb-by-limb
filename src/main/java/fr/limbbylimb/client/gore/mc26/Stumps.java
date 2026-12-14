package fr.limbbylimb.client.gore.mc26;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.limbbylimb.client.ClientConfig;
import fr.limbbylimb.client.pose.mc26.LimbPose;
import fr.limbbylimb.client.gore.GoreMaterial;
import fr.limbbylimb.client.gore.GoreTuning;
import fr.limbbylimb.client.gore.TornMesh;
import fr.limbbylimb.client.grab.mc26.GrabPose;
import fr.limbbylimb.limb.Limb;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The stumps of a player's missing limbs (26.x): the torn top of each, on the shoulder or hip it was
 * torn from ({@link TornMesh}, {@link TornMesh.Part#STUMP}), in the player's skin and the gore texture,
 * and with gore on, blood run down the side of the torso under a torn arm. Without a head, the torn
 * neck on the torso; a head being pulled off, still on, its neck stretched up to it. Submitted with the player's
 * model ({@code mixin.client.mc26.gore.LivingEntityRendererMixin}), once vanilla has posed it for its
 * layers: a stump follows the body (crouching, turning to swing) and a little of the swing the limb
 * would have had. Players and mannequins alike, in the third person and in the first-person body.
 */
public final class Stumps {

    private Stumps() {}

    public static void submit(AvatarRenderState state, PlayerModel model, PoseStack poseStack, SubmitNodeCollector collector) {
        LimbPose pose = LimbPose.of(state);
        if (state.isInvisible) return;
        boolean gore = ClientConfig.gore();
        Identifier skin = state.skin.body().texturePath();
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        Vector3fc pulled = GrabPose.headPull(state);
        if (pulled != null && pose.isPresent(Limb.HEAD)) neck(model, TornMesh.stretchedNeck(pulled, gore), skin, gore, poseStack, collector, state.lightCoords, overlay);
        if (!pose.changesModel()) return;
        boolean slim = state.skin.model() == PlayerModelType.SLIM;
        if (!pose.isPresent(Limb.HEAD)) {
            neck(model, TornMesh.of(Limb.HEAD, slim, pose.variantSeed(), TornMesh.Part.STUMP, gore), skin, gore, poseStack, collector, state.lightCoords, overlay);
        }
        for (Limb limb : Limb.LIMBS) {
            if (pose.isPresent(limb)) continue;
            TornMesh mesh = TornMesh.of(limb, slim, pose.variantSeed(), TornMesh.Part.STUMP, gore);
            poseStack.pushPose();
            model.root().translateAndRotate(poseStack);
            ModelPart part = part(model, limb);
            poseStack.translate(part.x / 16.0F, part.y / 16.0F, part.z / 16.0F);
            // A shoulder moves with the body; both keep a little of the limb's own swing.
            float swing = GoreTuning.STUMP_SWING;
            ModelPart body = limb.isArm() ? model.body : null;
            poseStack.rotate(new Quaternionf().rotationZYX(
                    (body != null ? body.zRot : 0) + swing * part.zRot,
                    (body != null ? body.yRot : 0) + swing * part.yRot,
                    (body != null ? body.xRot : 0) + swing * part.xRot));
            GoreQuads.submit(collector, poseStack, RenderTypes.entityTranslucent(skin), mesh.quads(TornMesh.Layer.SKIN), state.lightCoords, overlay);
            if (showsOuterLayer(state, limb)) {
                GoreQuads.submit(collector, poseStack, RenderTypes.entityTranslucent(skin), mesh.quads(TornMesh.Layer.SLEEVE), state.lightCoords, overlay);
            }
            if (gore) {
                GoreQuads.submit(collector, poseStack, RenderTypes.entityCutout(GoreMaterial.TEXTURE), mesh.quads(TornMesh.Layer.GORE), state.lightCoords, overlay);
            }
            poseStack.popPose();
            if (gore && limb.isArm()) bloodRun(model, limb, pose.variantSeed(), poseStack, collector, state.lightCoords, overlay);
        }
    }

    /** What is left of the neck on top of the torso (or the neck stretched by a pull), moving with the torso. */
    private static void neck(PlayerModel model, TornMesh mesh, Identifier skin, boolean gore, PoseStack poseStack, SubmitNodeCollector collector,
                             int light, int overlay) {
        poseStack.pushPose();
        model.root().translateAndRotate(poseStack);
        model.body.translateAndRotate(poseStack);
        GoreQuads.submit(collector, poseStack, RenderTypes.entityTranslucent(skin), mesh.quads(TornMesh.Layer.SKIN), light, overlay);
        if (gore) GoreQuads.submit(collector, poseStack, RenderTypes.entityCutout(GoreMaterial.TEXTURE), mesh.quads(TornMesh.Layer.GORE), light, overlay);
        poseStack.popPose();
    }

    /** Blood run down the side of the torso, under the stump of an arm. */
    private static void bloodRun(PlayerModel model, Limb limb, int seed, PoseStack poseStack, SubmitNodeCollector collector,
                                 int light, int overlay) {
        poseStack.pushPose();
        model.root().translateAndRotate(poseStack);
        model.body.translateAndRotate(poseStack);
        // Just off the torso's side (and its outer layer), from under the stump down.
        float side = limb.isRight() ? -1.0F : 1.0F;
        float x = side * (4.0F + GoreTuning.RUN_LIFT);
        float top = limb.pivot().y() + limb.tearY() - 1.0F;
        float bottom = top + GoreTuning.RUN_LENGTH;
        int[] run = GoreMaterial.run(seed + limb.ordinal());
        float u0 = run[0] / 64.0F;
        float u1 = (run[0] + run[2]) / 64.0F;
        float v0 = run[1] / 32.0F;
        float v1 = (run[1] + run[3]) / 32.0F;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(GoreMaterial.SPLATTER_TEXTURE), (pose, buffer) -> {
            Matrix4f matrix = pose.pose();
            Vector3f normal = pose.transformNormal(side, 0, 0, new Vector3f());
            float half = GoreTuning.RUN_WIDTH / 2.0F;
            vertex(buffer, matrix, normal, x, top, -half, u0, v0, light, overlay);
            vertex(buffer, matrix, normal, x, bottom, -half, u0, v1, light, overlay);
            vertex(buffer, matrix, normal, x, bottom, half, u1, v1, light, overlay);
            vertex(buffer, matrix, normal, x, top, half, u1, v0, light, overlay);
        });
        poseStack.popPose();
    }

    private static void vertex(VertexConsumer buffer, Matrix4f matrix, Vector3f normal, float x, float y, float z, float u, float v,
                               int light, int overlay) {
        Vector3f position = matrix.transformPosition(x / 16.0F, y / 16.0F, z / 16.0F, new Vector3f());
        buffer.addVertex(position.x, position.y, position.z, -1, u, v, overlay, light, normal.x, normal.y, normal.z);
    }

    private static boolean showsOuterLayer(AvatarRenderState state, Limb limb) {
        return switch (limb) {
            case RIGHT_ARM -> state.showRightSleeve;
            case LEFT_ARM -> state.showLeftSleeve;
            case RIGHT_LEG -> state.showRightPants;
            case LEFT_LEG -> state.showLeftPants;
            case HEAD -> state.showHat;
        };
    }

    private static ModelPart part(PlayerModel model, Limb limb) {
        return switch (limb) {
            case RIGHT_ARM -> model.rightArm;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_LEG -> model.rightLeg;
            case LEFT_LEG -> model.leftLeg;
            case HEAD -> model.head;
        };
    }
}
