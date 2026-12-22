package fr.limbbylimb.client.gore;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * What a piece of a body lying on the ground rests on (client only: a half of a split body, a headless
 * corpse): it stays while anything holds up one of its footprints, and once nothing does (the blocks
 * broken), it falls straight down, as an item would, onto whatever is below. Moved once a tick.
 */
public final class GroundFall {

    /** It is held up by what is within this of its lowest point (blocks). */
    private static final double SUPPORT_DEPTH = 0.06;
    /** Falling, as an item falls (blocks per tick, and the share of its speed kept each tick), found to land within this. */
    private static final double GRAVITY = 0.04;
    private static final double DRAG = 0.98;
    private static final double LANDING_STEP = 0.02;
    /** Fallen this far, out of the world: gone. */
    private static final double LOST_BELOW = 128.0;

    /** Where it touches the ground, from its lowest point up (world), before any drop. */
    private final List<AABB> footprints;
    private double drop;
    private double dropO;
    private double speed;
    private boolean resting;

    /** Lying on {@code footprints}, or ({@code resting} false) already falling at {@code speed} (blocks per tick, down: negative). */
    public GroundFall(List<AABB> footprints, boolean resting, double speed) {
        this.footprints = List.copyOf(footprints);
        this.resting = resting;
        this.speed = speed;
    }

    /** Whether something is just under {@code footprint}. */
    public static boolean holdsUp(ClientLevel level, AABB footprint) {
        return !level.noCollision(footprint.move(0.0, -SUPPORT_DEPTH, 0.0));
    }

    /** One tick; returns the speed it has just landed at (blocks per tick), 0 if it has not. */
    public double tick(ClientLevel level) {
        dropO = drop;
        // Out of this client's sight, there is no ground to know of: it waits.
        if (!isSeen(level)) return 0.0;
        if (resting) {
            if (supported(level, drop)) return 0.0;
            resting = false;
        }
        speed = (speed - GRAVITY) * DRAG;
        double next = drop + speed;
        for (double at = drop - LANDING_STEP; at > next - LANDING_STEP; at -= LANDING_STEP) {
            double step = Math.max(next, at);
            if (!supported(level, step)) continue;
            double landed = -speed;
            drop = step;
            speed = 0.0;
            resting = true;
            return landed;
        }
        drop = next;
        return 0.0;
    }

    private boolean isSeen(ClientLevel level) {
        for (AABB footprint : footprints) {
            if (!level.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(footprint.minX), SectionPos.blockToSectionCoord(footprint.minZ))) return false;
        }
        return true;
    }

    private boolean supported(ClientLevel level, double drop) {
        for (AABB footprint : footprints) if (holdsUp(level, footprint.move(0.0, drop, 0.0))) return true;
        return false;
    }

    /** How far it has dropped from where it was laid (blocks, down: negative). */
    public double drop() {
        return drop;
    }

    public double drop(float partialTick) {
        return dropO + (drop - dropO) * partialTick;
    }

    public boolean isResting() {
        return resting;
    }

    /** Whether it has fallen out of the world. */
    public boolean isLost() {
        return drop < -LOST_BELOW;
    }
}
