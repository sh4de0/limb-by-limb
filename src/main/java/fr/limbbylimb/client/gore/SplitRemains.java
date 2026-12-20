package fr.limbbylimb.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.limbbylimb.client.grab.HeldFrame;
import fr.limbbylimb.client.render.DrawTarget;
import fr.limbbylimb.client.render.Poses;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * The two halves of a body split in half, lying on the ground (client only): kept, whole, from the frame
 * they come to rest ({@link SplitRenderer}), drawn as they were then in the world, after the entities
 * ({@code ClientEvents}), and sunk into the ground at the end. The body itself is not drawn any more
 * ({@link #hides}, {@code mixin.client.HiddenBodyMixin}): it dies a moment later, and its corpse would
 * show whole. A client that did not see the split does not have them.
 */
public final class SplitRemains {

    private record Remains(SplitMesh mesh, ResourceLocation texture, HeldFrame frame, long born) {}

    private static final List<Remains> REMAINS = new ArrayList<>();
    /** The bodies not drawn: the entity itself, not its id (a player respawned is a new entity with the same id). */
    private static final Set<Entity> HIDDEN = Collections.newSetFromMap(new IdentityHashMap<>());
    private static long ticks;

    private SplitRemains() {}

    /** Whether {@code entity}, split in half and lying in halves, is not to be drawn any more. */
    public static boolean hides(Entity entity) {
        return !HIDDEN.isEmpty() && HIDDEN.contains(entity);
    }

    /** {@code body}'s halves have come to rest as {@code mesh} (its model's pixels), placed by {@code frame}. */
    static void keep(Entity body, SplitMesh mesh, ResourceLocation texture, HeldFrame frame) {
        HIDDEN.add(body);
        REMAINS.add(new Remains(mesh, texture, frame, ticks));
    }

    /** The end of a client tick: the halves sink and go in the end, a body gone from the world is forgotten. */
    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.isPaused()) return;
        ticks++;
        for (Iterator<Remains> it = REMAINS.iterator(); it.hasNext(); ) {
            Remains remains = it.next();
            if (ticks - remains.born() > GoreTuning.SPLIT_REMAINS_TICKS) it.remove();
        }
        HIDDEN.removeIf(Entity::isRemoved);
    }

    /** Draws into {@code target}, {@code view} placing world - {@code camera} coordinates, at {@code partialTick}. */
    public static void draw(DrawTarget target, PoseStack view, Vec3 camera, float partialTick) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || REMAINS.isEmpty()) return;
        for (Remains remains : REMAINS) {
            HeldFrame frame = remains.frame();
            float age = ticks - remains.born() + partialTick;
            float sink = Math.max(0.0F, age - (GoreTuning.SPLIT_REMAINS_TICKS - GoreTuning.SPLIT_SINK_TICKS)) / GoreTuning.SPLIT_SINK_TICKS;
            Vec3 feet = frame.feet();
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(feet.add(0.0, 0.3, 0.0)));
            view.pushPose();
            Vec3 at = feet.subtract(camera);
            view.translate(at.x, at.y - sink * GoreTuning.SPLIT_SINK_DEPTH * frame.scale(), at.z);
            // As the living entity renderer places a model: turned by the body's yaw, flipped, at the player's scale.
            Poses.rotateDegrees(view, Axis.YP, 180.0F - frame.bodyYaw());
            float scale = 0.9375F * frame.scale();
            view.scale(-scale, -scale, scale);
            view.translate(0.0F, -1.501F, 0.0F);
            SplitRenderer.draw(remains.mesh(), remains.texture(), light, OverlayTexture.NO_OVERLAY, view, target);
            view.popPose();
        }
    }

    /** For the automatic test: how many split bodies lie on the ground. */
    public static int count() {
        return REMAINS.size();
    }

    /** Leaving the world. */
    public static void clear() {
        REMAINS.clear();
        HIDDEN.clear();
    }
}
