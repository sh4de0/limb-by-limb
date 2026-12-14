package fr.limbbylimb.server;

import fr.limbbylimb.api.LimbRules;
import fr.limbbylimb.grab.GrabGeometry;
import fr.limbbylimb.grab.GrabTuning;
import fr.limbbylimb.limb.BodyFrame;
import fr.limbbylimb.limb.Limb;
import fr.limbbylimb.limb.LimbTuning;
import fr.limbbylimb.limb.SeveredLimb;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Collection;

/**
 * Tearing limbs and heads off a player (server): each torn limb is thrown off the body as a
 * {@link SeveredLimb}, from where it was, away from the body, or in the pull's direction when a grabber's
 * hand tears it. A head torn off by a grabber stays in their hand while the spine comes out, and is
 * thrown afterwards ({@link #throwHead}). Called by {@link PlayerLimbs} for the parts a change takes
 * away, and by {@link Grabs}; the clients see the tear itself from the state they receive.
 */
final class Dismemberment {

    private Dismemberment() {}

    static void tear(ServerPlayer player, Collection<Limb> limbs) {
        Level level = player.level();
        BodyFrame frame = new BodyFrame(player.position(), player.yBodyRot, 1.0F);
        RandomSource random = player.getRandom();
        int lifetime = ServerConfig.severedLimbTicks();
        for (Limb limb : limbs) {
            if (limb.isHead()) {
                throwHeadUp(player, frame, random, lifetime);
                continue;
            }
            Vector3f middle = new Vector3f(limb.pivot()).add(limb.axisX(false), (limb.tearY() + limb.endY()) / 2.0F, 0.0F);
            Vec3 at = frame.toWorld(middle).subtract(0.0, SeveredLimb.halfThickness(limb), 0.0);
            Vec3 side = frame.right().scale(limb.isRight() ? 1.0 : -1.0);
            // Arms fly off sideways; legs drop and kick out a little, forwards or back.
            Vec3 away = limb.isArm() ? side : side.scale(0.4).add(frame.forward().scale(random.nextDouble() - 0.5));
            Vec3 motion = away.scale(LimbTuning.THROW_SPEED)
                    .add(0.0, LimbTuning.THROW_UP, 0.0)
                    .add(spread(random), spread(random), spread(random))
                    .add(player.getDeltaMovement().scale(LimbTuning.CARRIED_MOTION));
            SeveredLimb severed = SeveredLimb.create(level, player.getUUID(), limb, at, motion, player.yBodyRot, lifetime);
            // Against a wall the limb's place may be inside it: start from the middle of the body instead.
            if (!level.noCollision(severed)) severed.setPos(player.getX(), at.y, player.getZ());
            level.addFreshEntity(severed);
        }
    }

    /**
     * {@code limb}, pulled straight out by a grabber's hand ({@link GrabGeometry#pullDirection}) from a
     * body placed as {@code frame}, flies off that way, carried along with the grabber's {@code carried} motion.
     */
    static void pulledOff(ServerPlayer player, Limb limb, BodyFrame frame, Vec3 carried) {
        Level level = player.level();
        Vector3f middle = new Vector3f(GrabGeometry.pullDirection(limb)).mul((limb.tearY() + limb.endY()) / 2.0F).add(limb.pivot());
        Vec3 at = frame.toWorld(middle).subtract(0.0, SeveredLimb.halfThickness(limb), 0.0);
        Vec3 motion = GrabGeometry.toWorldDirection(frame, GrabGeometry.pullDirection(limb)).normalize()
                .scale(GrabTuning.TEAR_THROW_SPEED)
                .add(0.0, GrabTuning.TEAR_THROW_UP, 0.0)
                .add(carried.scale(LimbTuning.CARRIED_MOTION));
        SeveredLimb severed = SeveredLimb.create(level, player.getUUID(), limb, at, motion, frame.bodyYaw(), ServerConfig.severedLimbTicks());
        if (!level.noCollision(severed)) severed.setPos(player.getX(), at.y, player.getZ());
        level.addFreshEntity(severed);
    }

    /** The head off the limb command: up out of the neck, a little to one side, the spine whipping out after it. */
    private static void throwHeadUp(ServerPlayer player, BodyFrame frame, RandomSource random, int lifetime) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        Vec3 motion = new Vec3(Math.cos(angle) * LimbTuning.HEAD_THROW_SIDE, LimbTuning.HEAD_THROW_UP, Math.sin(angle) * LimbTuning.HEAD_THROW_SIDE)
                .add(player.getDeltaMovement().scale(LimbTuning.CARRIED_MOTION));
        spawnHead(player, frame.toWorld(SeveredLimb.HEAD_CENTER), motion, frame.bodyYaw(), lifetime);
    }

    /**
     * The head a grabber tore off, thrown away from their hand: where it was then, its pull
     * {@code pullPixels} along {@link GrabGeometry#pullDirection} from the neck of the body placed as
     * {@code frame}, carried along with the grabber's {@code carried} motion.
     */
    static void throwHead(ServerPlayer player, BodyFrame frame, float pullPixels, Vec3 carried) {
        Vector3f center = new Vector3f(GrabGeometry.pullDirection(Limb.HEAD)).mul(pullPixels).add(SeveredLimb.HEAD_CENTER);
        Vec3 motion = GrabGeometry.toWorldDirection(frame, GrabGeometry.headThrowDirection()).normalize()
                .scale(GrabTuning.HEAD_THROW_SPEED)
                .add(0.0, GrabTuning.HEAD_THROW_UP, 0.0)
                .add(carried.scale(LimbTuning.CARRIED_MOTION));
        spawnHead(player, frame.toWorld(center), motion, frame.bodyYaw(), ServerConfig.severedLimbTicks());
    }

    private static void spawnHead(ServerPlayer player, Vec3 center, Vec3 motion, float bodyYaw, int lifetime) {
        Level level = player.level();
        Vec3 at = center.subtract(0.0, SeveredLimb.halfThickness(Limb.HEAD), 0.0);
        SeveredLimb head = SeveredLimb.create(level, player.getUUID(), Limb.HEAD, at, motion, bodyYaw, lifetime);
        if (!level.noCollision(head)) head.setPos(player.getX(), at.y, player.getZ());
        level.addFreshEntity(head);
    }

    /**
     * {@code player} has just lost their head: another mod may hear of it ({@link LimbRules}), and it kills
     * them unless a rule or the server setting says otherwise ({@link DecapitationDeaths}).
     */
    static void decapitated(ServerPlayer player) {
        LimbRules.decapitated(player);
        DecapitationDeaths.onDecapitated(player);
    }

    private static double spread(RandomSource random) {
        return (random.nextDouble() * 2.0 - 1.0) * LimbTuning.THROW_SPREAD;
    }
}
