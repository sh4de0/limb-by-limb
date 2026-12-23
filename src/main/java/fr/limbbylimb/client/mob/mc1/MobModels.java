package fr.limbbylimb.client.mob.mc1;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.limbbylimb.client.corpse.LeggedParts;
import fr.limbbylimb.client.gore.BodyLooks;
import fr.limbbylimb.client.gore.BodyShape;
import fr.limbbylimb.client.gore.ModelShapes;
import fr.limbbylimb.client.gore.NeckPlaces;
import fr.limbbylimb.client.gore.mc1.Stumps;
import fr.limbbylimb.client.grab.mc1.GrabPose;
import fr.limbbylimb.client.mob.ModelChanges;
import fr.limbbylimb.client.mob.SpiderParts;
import fr.limbbylimb.client.render.Poses;
import fr.limbbylimb.client.render.mc1.EntityFrame;
import fr.limbbylimb.limb.Limb;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * A mob that can lose its limbs, through its renderer's steps (1.x), called by the mixins of
 * {@code mixin.client.mc1}: its limbs and its grab taken when the game starts drawing it
 * ({@link #extract}); laid down to crawl without legs ({@link #lieDown}); posed held and its stumps drawn
 * once vanilla posed its model ({@link #submit}), and posed held again for each layer model that poses
 * itself anew ({@link #poseLayer}); and, each time a model is drawn for it (its own, its armour's, its
 * outer layers'), without its missing parts ({@link #draw}). Unlike 26.x, a model is not posed again
 * when drawn, nor is an armour model (it copies the mob's): posing it held there would blend twice. The
 * models are shared by every mob of a kind: a part hidden for one is shown again right after it is
 * drawn. Twin of {@code mc26.MobModels}.
 */
public final class MobModels {

    private MobModels() {}

    /** The game starts drawing {@code entity} (not a player) in {@code frame}. */
    public static void extract(LivingEntity entity, EntityFrame frame) {
        MobLimbs.extract(entity, frame);
        if (MobLimbs.of(frame).isActive()) GrabPose.extract(entity, frame);
    }

    /**
     * After vanilla turned the model by its body's yaw: a mob without legs lies on its front, as a player
     * crawling does ({@code PlayerRenderer.setupRotations}), at its own size.
     */
    public static void lieDown(EntityFrame frame, PoseStack poseStack) {
        SpiderModels.stand(frame, poseStack);
        MobLimbs limbs = MobLimbs.of(frame);
        if (!limbs.isCrawling()) return;
        Poses.rotateDegrees(poseStack, Axis.XP, -90.0F);
        poseStack.translate(0.0F, -1.0F * limbs.drawScale(), 0.3F * limbs.drawScale());
    }

    /**
     * Vanilla has just posed {@code renderer}'s model for {@code frame}: a held mob's limbs dangle, its
     * look is kept for the parts torn off it ({@link BodyLooks}), and its stumps are drawn.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void submit(LivingEntityRenderer renderer, EntityFrame frame, PoseStack poseStack, MultiBufferSource buffers, int light) {
        MobLimbs limbs = MobLimbs.of(frame);
        if (!limbs.isActive()) return;
        SpiderParts spider = SpiderParts.of(renderer.getModel());
        if (spider != null) SpiderModels.submit(renderer, spider, frame, poseStack, buffers, light);
        MobParts parts = MobParts.of(renderer.getModel());
        if (parts == null) return;
        float neck = parts.humanoid() != null && parts.humanoid().young ? 0.0F : parts.head().y;
        GrabPose.poseHeld(parts::part, frame);
        LeggedParts legged = LeggedModels.of(renderer.getModel());
        if (legged != null) GrabPose.poseCorpse(legged, frame);
        else GrabPose.poseCorpse(parts::part, parts.body(), frame);
        parts.copyOuterLayers();
        if (legged != null) frame.body().posed(legged);
        else frame.body().posed(parts::part, parts.body());
        GrabPose.cut(frame, renderer.getModel());
        BodyShape shape = ModelShapes.of(parts.body(), parts::part);
        if (shape == null) return;
        shape = shape.of(limbs.kind());
        shape = Stumps.babyShape(parts, shape);
        ResourceLocation texture = renderer.getTextureLocation(frame.entity());
        BodyLooks.record(limbs.owner(), texture, shape);
        NeckPlaces.record(limbs.owner(), neck, shape.head().minY());
        Stumps.submitMob(frame, limbs, renderer.getModel(), parts, shape, texture, poseStack, buffers, light);
    }

    /** A layer's own {@code model} has just been posed anew by vanilla for {@code frame} (a drowned's or a stray's outer layer): held, its limbs dangle. */
    public static void poseLayer(EntityModel<?> model, EntityFrame frame) {
        if (!MobLimbs.of(frame).isActive()) return;
        MobParts parts = MobParts.of(model);
        if (parts == null) return;
        GrabPose.poseHeld(parts::part, frame);
        LeggedParts legged = LeggedModels.of(model);
        if (legged != null) GrabPose.poseCorpse(legged, frame);
        else GrabPose.poseCorpse(parts::part, parts.body(), frame);
        parts.copyOuterLayers();
    }

    /**
     * {@code model} is about to be drawn for {@code frame}, posed: its missing parts are hidden, and an
     * illager missing an arm uncrosses its arms (the one left hangs at its side). Returns what to
     * {@link ModelChanges#undo} once it is drawn, or null if nothing changed.
     */
    @Nullable
    public static ModelChanges draw(EntityModel<?> model, EntityFrame frame) {
        MobLimbs limbs = MobLimbs.of(frame);
        SpiderParts spider = limbs.isActive() ? SpiderParts.of(model) : null;
        if (spider != null) return SpiderModels.draw(spider, frame);
        MobParts parts = MobParts.of(model);
        if (parts == null) return null;
        // Split in half, the head and torso are drawn cut apart by the mod.
        ModelChanges changes = GrabPose.hideSplit(frame, parts.head(), parts.outerLayer(Limb.HEAD), parts.body());
        // Held, an illager's arms thrash like anyone's: not crossed. Nor dead.
        if (GrabPose.heldFrame(frame) != null || frame.body().isCorpse()) changes = uncross(limbs, parts, changes);
        changes = GrabPose.hideTorn(frame, model, parts::part, parts::outerLayer, changes);
        if (!limbs.changesModel()) return changes;
        if (changes == null) changes = new ModelChanges();
        for (Limb limb : Limb.values()) {
            if (limbs.isPresent(limb)) continue;
            changes.hide(parts.part(limb));
            changes.hide(parts.outerLayer(limb));
        }
        boolean armMissing = !limbs.isPresent(Limb.RIGHT_ARM) || !limbs.isPresent(Limb.LEFT_ARM);
        return armMissing ? uncross(limbs, parts, changes) : changes;
    }

    /** Shows an illager's own two arms in place of its crossed ones, if they are, adding to {@code changes}. */
    @Nullable
    public static ModelChanges uncross(MobLimbs limbs, MobParts parts, @Nullable ModelChanges changes) {
        ModelPart crossed = parts.crossedArms();
        if (crossed == null || !crossed.visible) return changes;
        if (changes == null) changes = new ModelChanges();
        changes.hide(crossed);
        for (Limb arm : new Limb[] {Limb.RIGHT_ARM, Limb.LEFT_ARM}) if (limbs.isPresent(arm)) changes.show(parts.part(arm));
        return changes;
    }
}
