package fr.limbbylimb.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.limbbylimb.client.grab.HeldFrame;
import fr.limbbylimb.client.grab.SplitPose;
import fr.limbbylimb.client.render.DrawTarget;
import fr.limbbylimb.limb.BodyKind;
import fr.limbbylimb.limb.Limb;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Draws a body being split in half: its head and torso, which the model's own draw leaves out this frame
 * (the generations' {@code GrabPose.hideSplit} and {@code MobModels.draw}), cut and bent apart
 * ({@link SplitMesh}), in its texture, and the cut in the gore texture. Its limbs are the model's own, posed
 * with their half by the grab, and the stumps of those it lost go with their half too. Once the halves lie on the ground they are kept, whole, to be drawn in
 * the world after the body is gone ({@link SplitRemains}). Called by each generation's {@code Stumps} once
 * the model is posed.
 */
public final class SplitRenderer {

    /**
     * What a body's halves are drawn from: its model's root (null if the parts hang from nothing that
     * moves), the parts of its head and of its torso to cut (the first of each its main box), the limbs
     * that go with the halves (with their outer layers), the stumps of those it lost, its texture, what it
     * is made of, gore, light.
     */
    public record Body(@Nullable ModelPart root, List<ModelPart> head, List<ModelPart> torso, List<ModelPart> limbs, Stumps stumps,
                       ResourceLocation texture, BodyKind kind, boolean gore, int light, int overlay) {}

    /**
     * What the stumps of a split body's lost limbs are cut from ({@link TornMesh}, as {@link StumpRenderer}
     * draws them): its model's limb parts (posed with their half by the grab), which it has, its look,
     * which outer layers it shows, its stumps' variant.
     */
    public record Stumps(Function<Limb, ModelPart> parts, Predicate<Limb> present, BodyShape shape, Predicate<Limb> showsOuterLayer,
                         int seed) {}

    private SplitRenderer() {}

    /**
     * Draws {@code body} split as {@code split} says, placed in the world as {@code frame} says; once
     * laid, keeps the halves of {@code entity} (null: an entity this client does not know).
     */
    public static void draw(Body body, SplitPose split, HeldFrame frame, @Nullable Entity entity, PoseStack poseStack, DrawTarget target) {
        if (split.isLaid() && entity != null && !SplitRemains.hides(entity)) {
            SplitRemains.keep(entity, SplitMesh.half(body, split, 1.0F), SplitMesh.half(body, split, -1.0F), body.texture(), frame);
            return;
        }
        draw(SplitMesh.of(body, split), body.texture(), body.light(), body.overlay(), poseStack, target);
    }

    /** Draws {@code mesh} in model space, as {@code poseStack} places it. */
    static void draw(SplitMesh mesh, ResourceLocation texture, int light, int overlay, PoseStack poseStack, DrawTarget target) {
        GoreQuads.draw(target, poseStack, RenderType.entityTranslucent(texture), mesh.skin, light, overlay);
        RenderType cut = mesh.gore ? RenderType.entityCutoutNoCull(GoreMaterial.TEXTURE) : RenderType.entityTranslucent(texture);
        GoreQuads.draw(target, poseStack, cut, mesh.cut, light, overlay);
    }
}
