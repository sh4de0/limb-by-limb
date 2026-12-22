package fr.limbbylimb.client.gore;

import fr.limbbylimb.limb.Limb;
import fr.limbbylimb.limb.SeveredLimb;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Where a torn-off head is drawn, in the grabber's hand ({@code client.grab.GrabScene}) or thrown
 * ({@link SeveredLimb}): its middle ({@link SeveredLimb#HEAD_CENTER}) in the world, and its turn, the
 * way {@code mc26.SeveredLimbRenderer} turns a severed limb (then x and y flipped, as the living entity
 * renderer flips a model). Turns the head's own pixels (the neck at 0, y down) into the world, so that
 * the spine hangs from where the head is drawn.
 */
public record HeadPlacement(Vec3 center, Quaternionfc rotation, float scale) {

    /** A head's pixel at {@code pixels} (its own space), in the world. */
    public Vec3 toWorld(Vector3fc pixels) {
        Vector3f local = new Vector3f(pixels).sub(SeveredLimb.HEAD_CENTER).mul(-1.0F, -1.0F, 1.0F).mul(Limb.PIXEL * scale);
        rotation.transform(local);
        return center.add(local.x, local.y, local.z);
    }

    /** The head's direction {@code direction} (its own space) in the world. */
    public Vector3f direction(Vector3fc direction) {
        return rotation.transform(new Vector3f(direction).mul(-1.0F, -1.0F, 1.0F));
    }

    /** A thrown head, where its entity is drawn at {@code partialTick}. */
    public static HeadPlacement of(SeveredLimb head, float partialTick) {
        float scale = head.scale();
        Vec3 at = head.getPosition(partialTick).add(head.drawnOffset(partialTick)).add(0.0, head.middleHeight(partialTick, new Vector3f(SeveredLimb.halfThickness(Limb.HEAD) * scale)) - head.sink(partialTick), 0.0);
        return new HeadPlacement(at, head.orientation(partialTick, new Quaternionf()), scale);
    }

    /**
     * This placement moved by {@code offset} and turned by {@code turn}, by {@code weight} (0: not at all):
     * how a thrown head starts from where the hand held it ({@link #offsetTo}, {@link #turnTo}, taken once)
     * and goes its own way, following its entity as it moves.
     */
    public HeadPlacement shifted(Vec3 offset, Quaternionfc turn, float weight) {
        Quaternionf partial = new Quaternionf().slerp(turn, Mth.clamp(weight, 0.0F, 1.0F));
        return new HeadPlacement(center.add(offset.scale(weight)), partial.mul(rotation, new Quaternionf()), scale);
    }

    /** The move from this placement to {@code to}: its offset and its turn ({@link #shifted}). */
    public Vec3 offsetTo(HeadPlacement to) {
        return to.center.subtract(center);
    }

    public Quaternionf turnTo(HeadPlacement to) {
        return new Quaternionf(to.rotation).mul(new Quaternionf(rotation).conjugate());
    }
}
