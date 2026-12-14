package fr.limbbylimb.client.gore.mc26;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.limbbylimb.client.ClientConfig;
import fr.limbbylimb.client.gore.BodyShape;
import fr.limbbylimb.client.gore.StumpRenderer;
import fr.limbbylimb.client.grab.mc26.GrabPose;
import fr.limbbylimb.client.mob.mc26.MobLimbs;
import fr.limbbylimb.client.mob.mc26.MobParts;
import fr.limbbylimb.client.pose.LimbPose;
import fr.limbbylimb.client.pose.mc26.LimbPoses;
import fr.limbbylimb.client.render.mc26.SubmitTarget;
import fr.limbbylimb.limb.Limb;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;

/**
 * The stumps of a body's missing limbs (26.x), drawn by {@link StumpRenderer} from the body's render state,
 * submitted with the body's model ({@code mixin.client.mc26.gore.LivingEntityRendererMixin}) once vanilla
 * has posed it for its layers. Players and mannequins ({@link #submit}), in the third person and in the
 * first-person body; mobs built like them ({@link #submitMob}), whose bone or wood shows no gore.
 */
public final class Stumps {

    private Stumps() {}

    public static void submit(AvatarRenderState state, PlayerModel model, PoseStack poseStack, SubmitNodeCollector collector) {
        LimbPose pose = LimbPoses.of(state);
        if (state.isInvisible) return;
        BodyShape shape = BodyShape.player(state.skin.model() == PlayerModelType.SLIM);
        StumpRenderer.Body body = new StumpRenderer.Body(model.root(), model.body, limb -> part(model, limb), shape, state.skin.body().texturePath(),
                limb -> showsOuterLayer(state, limb), ClientConfig.gore(), pose.variantSeed(), state.lightCoords,
                LivingEntityRenderer.getOverlayCoords(state, 0.0F), 1.0F);
        StumpRenderer.draw(body, pose.changesModel(), pose::isPresent, GrabPose.headPull(state), poseStack, new SubmitTarget(collector));
    }

    /**
     * A mob's stumps, its model's parts {@code parts}, its look {@code shape} and {@code texture}, its gore
     * drawn {@code scale} times its model's pixels (see {@code MobModels.submit}).
     */
    public static void submitMob(LivingEntityRenderState state, MobLimbs limbs, MobParts parts, BodyShape shape, Identifier texture,
                                 float scale, PoseStack poseStack, SubmitNodeCollector collector) {
        if (state.isInvisible) return;
        StumpRenderer.Body body = new StumpRenderer.Body(parts.root(), parts.body(), parts::part, shape, texture, limb -> false,
                ClientConfig.gore() && limbs.kind().bleeds(), limbs.variantSeed(), state.lightCoords,
                LivingEntityRenderer.getOverlayCoords(state, 0.0F), scale);
        StumpRenderer.draw(body, limbs.changesModel(), limbs::isPresent, GrabPose.headPull(state), poseStack, new SubmitTarget(collector));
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
