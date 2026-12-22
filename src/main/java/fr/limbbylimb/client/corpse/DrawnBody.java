package fr.limbbylimb.client.corpse;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.limbbylimb.limb.Limb;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * One living entity's frame, as far as {@link Corpses} are concerned: carried by its render state (26.x,
 * {@link Holder}) or its {@code EntityFrame} (1.x). A corpse is placed, turned and posed by its {@link Corpse};
 * how any other body that could become one is drawn is noted. Called where each generation's renderer
 * places the entity, turns its model ({@link #turn}) and has posed it ({@link #pose}).
 */
public final class DrawnBody {

    /** What a living entity's render state carries (26.x). */
    public interface Holder {
        DrawnBody limbbylimb$drawnBody();
    }

    /** Which way is down in a corpse's model, and how far that way the ground is (model pixels). */
    public record Lying(Vector3f down, float ground) {}

    @Nullable
    private Corpse corpse;
    private float partialTick;
    @Nullable
    private BodyPose noted;

    /** The game starts drawing {@code entity} at {@code partialTick}. */
    public void begin(LivingEntity entity, float partialTick) {
        this.partialTick = partialTick;
        corpse = Corpses.of(entity);
        // The dead player themself is still read for their first-person hands.
        if (corpse != null && corpse.body != entity) corpse = null;
        noted = corpse == null ? Corpses.lastDrawn(entity, partialTick) : null;
        if (corpse != null) corpse.draws++;
    }

    public boolean isCorpse() {
        return corpse != null;
    }

    /** Where a corpse's model is placed (world). */
    public Vec3 place() {
        return corpse.pose(partialTick).place;
    }

    /** The model of a body that is no corpse is placed at {@code x}, {@code y}, {@code z} (world), everything taken into account. */
    public void placed(double x, double y, double z) {
        if (noted != null) noted.place = new Vec3(x, y, z);
    }

    /** In place of {@code vanilla}, which turns the model (from its feet) by its body's yaw, its swimming, its death. */
    public void turn(PoseStack poseStack, Runnable vanilla) {
        if (corpse != null) {
            corpse.pose(partialTick).applyRoot(poseStack);
            return;
        }
        if (noted == null) {
            vanilla.run();
            return;
        }
        Matrix4f before = new Matrix4f(poseStack.last().pose());
        vanilla.run();
        noted.takeRoot(before, poseStack.last().pose());
    }

    /** A model of a corpse has been posed by the game: posed as the corpse lies, each part handed to {@code remember} first. */
    public void pose(Function<Limb, ModelPart> parts, ModelPart torso, Consumer<ModelPart> remember) {
        if (corpse != null) corpse.pose(partialTick).applyParts(parts, torso, remember);
    }

    /** The body's own model is posed, as it will be drawn. */
    public void posed(Function<Limb, ModelPart> parts, ModelPart torso) {
        if (noted != null) noted.takeParts(parts, torso);
    }

    /** How a corpse lies this frame, for what hangs from its stumps; null for any other body. */
    @Nullable
    public Lying lying() {
        if (corpse == null) return null;
        corpse.pose(partialTick);
        Vector3f down = new Vector3f();
        return new Lying(down, corpse.down(down));
    }
}
