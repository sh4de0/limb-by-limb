package fr.limbbylimb.client.gore.mc26;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.limbbylimb.client.ClientConfig;
import fr.limbbylimb.client.gore.BodyShape;
import fr.limbbylimb.client.mob.mc26.MobLimbs;
import fr.limbbylimb.client.mob.mc26.MobParts;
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
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The stumps of a body's missing limbs (26.x): the torn top of each, on the shoulder or hip it was torn
 * from ({@link TornMesh}, {@link TornMesh.Part#STUMP}), in the body's skin or texture and the gore
 * texture, and with gore on, blood run down the side of the torso under a torn arm. Without a head, the
 * torn neck on the torso; a head being pulled off, still on, its neck stretched up to it. Submitted with
 * the body's model ({@code mixin.client.mc26.gore.LivingEntityRendererMixin}), once vanilla has posed it
 * for its layers: a stump follows the body (crouching, turning to swing) and a little of the swing the
 * limb would have had. Players and mannequins ({@link #submit}), in the third person and in the
 * first-person body; mobs built like them ({@link #submitMob}), whose bone or wood shows no gore.
 */
public final class Stumps {

    /** What the stumps of one body are drawn from. */
    private record Body(ModelPart root, ModelPart torso, Function<Limb, ModelPart> parts, BodyShape shape, Identifier texture,
                        Predicate<Limb> showsOuterLayer, boolean gore, int seed, int light, int overlay) {}

    private Stumps() {}

    public static void submit(AvatarRenderState state, PlayerModel model, PoseStack poseStack, SubmitNodeCollector collector) {
        LimbPose pose = LimbPose.of(state);
        if (state.isInvisible) return;
        BodyShape shape = BodyShape.player(state.skin.model() == PlayerModelType.SLIM);
        Body body = new Body(model.root(), model.body, limb -> part(model, limb), shape, state.skin.body().texturePath(),
                limb -> showsOuterLayer(state, limb), ClientConfig.gore(), pose.variantSeed(), state.lightCoords,
                LivingEntityRenderer.getOverlayCoords(state, 0.0F));
        submit(body, state, pose.changesModel(), pose::isPresent, poseStack, collector);
    }

    /** A mob's stumps, its model's parts {@code parts}, its look {@code shape} and {@code texture}. */
    public static void submitMob(LivingEntityRenderState state, MobLimbs limbs, MobParts parts, BodyShape shape, Identifier texture,
                                 PoseStack poseStack, SubmitNodeCollector collector) {
        if (state.isInvisible) return;
        Body body = new Body(parts.root(), parts.body(), parts::part, shape, texture, limb -> false,
                ClientConfig.gore() && limbs.kind().bleeds(), limbs.variantSeed(), state.lightCoords,
                LivingEntityRenderer.getOverlayCoords(state, 0.0F));
        submit(body, state, limbs.changesModel(), limbs::isPresent, poseStack, collector);
    }

    private static void submit(Body body, LivingEntityRenderState state, boolean changed, Predicate<Limb> present, PoseStack poseStack,
                               SubmitNodeCollector collector) {
        Vector3fc pulled = GrabPose.headPull(state);
        if (pulled != null && present.test(Limb.HEAD)) neck(body, TornMesh.stretchedNeck(pulled, body.gore(), body.shape()), poseStack, collector);
        if (!changed) return;
        if (!present.test(Limb.HEAD)) neck(body, TornMesh.of(Limb.HEAD, body.shape(), body.seed(), TornMesh.Part.STUMP, body.gore()), poseStack, collector);
        for (Limb limb : Limb.LIMBS) {
            if (present.test(limb)) continue;
            TornMesh mesh = TornMesh.of(limb, body.shape(), body.seed(), TornMesh.Part.STUMP, body.gore());
            poseStack.pushPose();
            body.root().translateAndRotate(poseStack);
            ModelPart part = body.parts().apply(limb);
            poseStack.translate(part.x / 16.0F, part.y / 16.0F, part.z / 16.0F);
            // A shoulder moves with the body; both keep a little of the limb's own swing.
            float swing = GoreTuning.STUMP_SWING;
            ModelPart torso = limb.isArm() ? body.torso() : null;
            poseStack.rotate(new Quaternionf().rotationZYX(
                    (torso != null ? torso.zRot : 0) + swing * part.zRot,
                    (torso != null ? torso.yRot : 0) + swing * part.yRot,
                    (torso != null ? torso.xRot : 0) + swing * part.xRot));
            GoreQuads.submit(collector, poseStack, RenderTypes.entityTranslucent(body.texture()), mesh.quads(TornMesh.Layer.SKIN), body.light(), body.overlay());
            if (body.showsOuterLayer().test(limb)) {
                GoreQuads.submit(collector, poseStack, RenderTypes.entityTranslucent(body.texture()), mesh.quads(TornMesh.Layer.SLEEVE), body.light(), body.overlay());
            }
            if (body.gore()) {
                GoreQuads.submit(collector, poseStack, RenderTypes.entityCutout(GoreMaterial.TEXTURE), mesh.quads(TornMesh.Layer.GORE), body.light(), body.overlay());
            }
            poseStack.popPose();
            if (body.gore() && limb.isArm()) bloodRun(body, limb, poseStack, collector);
        }
    }

    /** What is left of the neck on top of the torso (or the neck stretched by a pull), moving with the torso. */
    private static void neck(Body body, TornMesh mesh, PoseStack poseStack, SubmitNodeCollector collector) {
        poseStack.pushPose();
        body.root().translateAndRotate(poseStack);
        body.torso().translateAndRotate(poseStack);
        GoreQuads.submit(collector, poseStack, RenderTypes.entityTranslucent(body.texture()), mesh.quads(TornMesh.Layer.SKIN), body.light(), body.overlay());
        if (body.gore()) {
            GoreQuads.submit(collector, poseStack, RenderTypes.entityCutout(GoreMaterial.TEXTURE), mesh.quads(TornMesh.Layer.GORE), body.light(), body.overlay());
        }
        poseStack.popPose();
    }

    /** Blood run down the side of the torso, under the stump of an arm. */
    private static void bloodRun(Body body, Limb limb, PoseStack poseStack, SubmitNodeCollector collector) {
        poseStack.pushPose();
        body.root().translateAndRotate(poseStack);
        body.torso().translateAndRotate(poseStack);
        // Just off the torso's side (and its outer layer), from under the stump down.
        float side = limb.isRight() ? -1.0F : 1.0F;
        float x = side * (body.shape().torsoHalfWidth() + GoreTuning.RUN_LIFT);
        float top = limb.pivot().y() + limb.tearY() - 1.0F;
        float bottom = top + GoreTuning.RUN_LENGTH;
        int[] run = GoreMaterial.run(body.seed() + limb.ordinal());
        float u0 = run[0] / 64.0F;
        float u1 = (run[0] + run[2]) / 64.0F;
        float v0 = run[1] / 32.0F;
        float v1 = (run[1] + run[3]) / 32.0F;
        int light = body.light();
        int overlay = body.overlay();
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
