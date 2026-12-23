package fr.limbbylimb.ragdoll.level;

import fr.limbbylimb.ragdoll.Pusher;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/** The players who may walk into a ragdoll, on either side: not spectators, nor anyone dead or carried. */
public final class Pushers {

    /** Players come this close (blocks) to be asked about: what they touch is the ragdoll's to say. */
    private static final double MARGIN = 0.5;
    /** Nobody runs faster (blocks per tick); on the server, a late packet brings two ticks' way at once, and a cheat any. */
    private static final double MAX_SPEED = 0.6;
    /** Further in a tick, they were moved there: they push nothing on their way. */
    private static final double TELEPORT = 4.0;

    private Pushers() {}

    /** Those in or beside {@code box} (world) this tick. */
    public static List<Pusher> near(Level level, AABB box) {
        List<Pusher> near = List.of();
        AABB around = box.inflate(MARGIN);
        for (Player player : level.players()) {
            if (!player.getBoundingBox().intersects(around) || !pushes(player)) continue;
            if (near.isEmpty()) near = new ArrayList<>();
            near.add(of(player));
        }
        return near;
    }

    /** Whether {@code player} pushes what they walk into at all. */
    public static boolean pushes(Player player) {
        return player.isAlive() && !player.isSpectator() && !player.isPassenger();
    }

    /** {@code player} as they are now, moving as they did since their last tick. */
    public static Pusher of(Player player) {
        double x = player.getX() - player.xo;
        double y = player.getY() - player.yo;
        double z = player.getZ() - player.zo;
        double length = Math.sqrt(x * x + y * y + z * z);
        double kept = length > TELEPORT ? 0.0 : length > MAX_SPEED ? MAX_SPEED / length : 1.0;
        AABB box = player.getBoundingBox();
        return new Pusher(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, x * kept, y * kept, z * kept);
    }
}
