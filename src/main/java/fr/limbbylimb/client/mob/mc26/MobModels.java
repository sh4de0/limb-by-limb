package fr.limbbylimb.client.mob.mc26;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.limbbylimb.client.gore.BodyShape;
import fr.limbbylimb.client.gore.mc26.BodyLooks;
import fr.limbbylimb.client.gore.mc26.ModelShapes;
import fr.limbbylimb.client.gore.mc26.Stumps;
import fr.limbbylimb.client.grab.mc26.GrabPose;
import fr.limbbylimb.limb.Limb;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A mob that can lose its limbs, through its renderer's steps (26.x), called by the mixins of
 * {@code mixin.client.mc26.mob} and {@code mixin.client.mc26.gore.LivingEntityRendererMixin}: its limbs
 * and its grab taken once its state is extracted ({@link #extract}); laid down to crawl without legs
 * ({@link #lieDown}); posed held and its stumps submitted once vanilla posed its model ({@link #submit});
 * and, each time a model is drawn for it (its own, its armour's, its outer layers'), posed held again
 * and without its missing parts ({@link #draw}). The models are shared by every mob of a kind: a part
 * hidden for one is shown again right after it is drawn.
 */
public final class MobModels {

    /** What {@link #draw} changed on a model, to put back once it is drawn. */
    public static final class Changes {
        private final List<ModelPart> hidden = new ArrayList<>();
        private final List<ModelPart> shown = new ArrayList<>();

        private void hide(ModelPart part) {
            if (!part.visible) return;
            part.visible = false;
            hidden.add(part);
        }

        private void show(ModelPart part) {
            if (part.visible) return;
            part.visible = true;
            shown.add(part);
        }

        /** Puts the model's parts back as vanilla left them. */
        public void undo() {
            for (ModelPart part : hidden) part.visible = true;
            for (ModelPart part : shown) part.visible = false;
        }
    }

    private MobModels() {}

    /** {@code state} has just been extracted for {@code entity} (not a player), at {@code partialTick}. */
    public static void extract(LivingEntity entity, LivingEntityRenderState state, float partialTick) {
        MobLimbs.extract(entity, state);
        if (MobLimbs.of(state).isActive()) GrabPose.extract(entity, state, partialTick);
    }

    /**
     * After vanilla turned the model by its body's yaw: a mob without legs lies on its front, as a player
     * crawling does ({@code AvatarRenderer.setupRotations}), at its own size.
     */
    public static void lieDown(LivingEntityRenderState state, PoseStack poseStack) {
        MobLimbs limbs = MobLimbs.of(state);
        if (!limbs.isCrawling()) return;
        poseStack.rotateDegrees(Axis.XP, -90.0F);
        poseStack.translate(0.0F, -1.0F * limbs.drawScale(), 0.3F * limbs.drawScale());
    }

    /**
     * Vanilla has just posed {@code renderer}'s model for {@code state}: a held mob's limbs dangle, its
     * look is kept for the parts torn off it ({@link BodyLooks}), and its stumps are submitted.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void submit(LivingEntityRenderer renderer, LivingEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
        MobLimbs limbs = MobLimbs.of(state);
        if (!limbs.isActive()) return;
        Model<?> model = renderer.getModel();
        MobParts parts = MobParts.of(model);
        if (parts == null) return;
        GrabPose.poseHeld(parts::part, state);
        BodyShape shape = ModelShapes.of(model, parts);
        if (shape == null) return;
        Identifier texture = renderer.getTextureLocation(state);
        BodyLooks.record(limbs.owner(), texture, shape);
        Stumps.submitMob(state, limbs, parts, shape, texture, poseStack, collector);
    }

    /**
     * {@code model} is about to be drawn for {@code state}, vanilla's pose set: held, its limbs dangle;
     * its missing parts are hidden, and an illager missing an arm uncrosses its arms (the one left hangs
     * at its side). Returns what to {@link Changes#undo} once it is drawn, or null if nothing changed.
     */
    @Nullable
    public static Changes draw(Model<?> model, LivingEntityRenderState state) {
        MobLimbs limbs = MobLimbs.of(state);
        if (!limbs.isActive()) return null;
        MobParts parts = MobParts.of(model);
        if (parts == null) return null;
        GrabPose.poseHeld(parts::part, state);
        if (!limbs.changesModel()) return null;
        Changes changes = new Changes();
        for (Limb limb : Limb.values()) if (!limbs.isPresent(limb)) changes.hide(parts.part(limb));
        ModelPart crossed = parts.crossedArms();
        boolean armMissing = !limbs.isPresent(Limb.RIGHT_ARM) || !limbs.isPresent(Limb.LEFT_ARM);
        if (crossed != null && crossed.visible && armMissing) {
            changes.hide(crossed);
            for (Limb arm : new Limb[] {Limb.RIGHT_ARM, Limb.LEFT_ARM}) if (limbs.isPresent(arm)) changes.show(parts.part(arm));
        }
        return changes;
    }
}
