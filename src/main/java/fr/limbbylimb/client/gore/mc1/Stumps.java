package fr.limbbylimb.client.gore.mc1;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.limbbylimb.client.gore.BodyShape;
import fr.limbbylimb.client.gore.StumpRenderer;
import fr.limbbylimb.client.mob.mc1.MobLimbs;
import fr.limbbylimb.client.mob.mc1.MobParts;
import fr.limbbylimb.client.render.mc1.EntityFrame;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;

/**
 * The stumps of a body's missing limbs (1.x), drawn by {@link StumpRenderer} from the body's
 * {@link EntityFrame}, into the entity's buffers ({@code mixin.client.mc1.LivingEntityRendererMixin}) once
 * vanilla has posed its model. Players ({@link #submit}), in the third person and in the first-person
 * body; mobs built like them ({@link #submitMob}), whose bone or wood shows no gore. Not drawn yet before
 * 26.1. Twin of {@code mc26.Stumps}.
 */
public final class Stumps {

    private Stumps() {}

    public static void submit(EntityFrame frame, PlayerModel<?> model, PoseStack poseStack, MultiBufferSource buffers, int light) {
    }

    /** A mob's stumps, its model's parts {@code parts}, its look {@code shape} and {@code texture}. */
    public static void submitMob(EntityFrame frame, MobLimbs limbs, MobParts parts, BodyShape shape, ResourceLocation texture,
                                 PoseStack poseStack, MultiBufferSource buffers, int light) {
    }
}
