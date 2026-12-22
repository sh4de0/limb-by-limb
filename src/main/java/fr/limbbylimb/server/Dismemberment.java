package fr.limbbylimb.server;

import fr.limbbylimb.api.LimbRules;
import fr.limbbylimb.grab.GrabGeometry;
import fr.limbbylimb.grab.GrabTuning;
import fr.limbbylimb.limb.BodyFrame;
import fr.limbbylimb.limb.BodyKind;
import fr.limbbylimb.limb.Limb;
import fr.limbbylimb.limb.LimbBodies;
import fr.limbbylimb.limb.LimbTuning;
import fr.limbbylimb.limb.SeveredLimb;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Collection;

/**
 * Tearing limbs and heads off a player or a mob (server): each torn limb is thrown off the body as a
 * {@link SeveredLimb}, from where it was, away from the body, or in the pull's direction when a grabber's
 * hand tears it. A head torn off by a grabber stays in their hand while the spine comes out, and is
 * thrown afterwards ({@link #throwHead}). Called by {@link EntityLimbs} for the parts a change takes
 * away, and by {@link Grabs}; the clients see the tear itself from the state they receive.
 */
final class Dismemberment {

    /** How long a grabber who tore a mob's head off counts as its killer (ticks, as long as a player's hit). */
    private static final int LAST_HURT_TICKS = 100;

    private Dismemberment() {}

    static void tear(LivingEntity body, Collection<Limb> limbs) {
        Level level = body.level();
        BodyFrame frame = new BodyFrame(body.position(), body.yBodyRot, LimbBodies.frameScale(body));
        RandomSource random = body.getRandom();
        int lifetime = ServerConfig.severedLimbTicks();
        for (Limb limb : limbs) {
            if (limb.isHead()) {
                throwHeadUp(body, frame, random, lifetime);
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
                    .add(body.getDeltaMovement().scale(LimbTuning.CARRIED_MOTION));
            SeveredLimb severed = SeveredLimb.create(level, body, limb, at, motion, body.yBodyRot, lifetime);
            // Against a wall the limb's place may be inside it: start from the middle of the body instead.
            if (!level.noCollision(severed)) severed.setPos(body.getX(), at.y, body.getZ());
            level.addFreshEntity(severed);
        }
    }

    /**
     * {@code limb}, pulled straight out by a grabber's hand ({@link GrabGeometry#pullDirection}) from a
     * body placed as {@code frame}, flies off that way, carried along with the grabber's {@code carried} motion.
     */
    static void pulledOff(LivingEntity body, Limb limb, BodyFrame frame, Vec3 carried) {
        Level level = body.level();
        Vector3f middle = new Vector3f(GrabGeometry.pullDirection(limb)).mul((limb.tearY() + limb.endY()) / 2.0F + GrabTuning.TEAR_SNAP_PULL)
                .add(limb.pivot());
        Vec3 at = frame.toWorld(middle).subtract(0.0, SeveredLimb.halfThickness(limb), 0.0);
        Vec3 motion = GrabGeometry.toWorldDirection(frame, GrabGeometry.pullDirection(limb)).normalize()
                .scale(GrabTuning.TEAR_THROW_SPEED)
                .add(0.0, GrabTuning.TEAR_THROW_UP, 0.0)
                .add(carried.scale(LimbTuning.CARRIED_MOTION));
        SeveredLimb severed = SeveredLimb.create(level, body, limb, at, motion, frame.bodyYaw(), ServerConfig.severedLimbTicks());
        if (!level.noCollision(severed)) severed.setPos(body.getX(), at.y, body.getZ());
        level.addFreshEntity(severed);
    }

    /** The head off the limb command: up out of the neck, a little to one side, the spine whipping out after it. */
    private static void throwHeadUp(LivingEntity body, BodyFrame frame, RandomSource random, int lifetime) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        Vec3 motion = new Vec3(Math.cos(angle) * LimbTuning.HEAD_THROW_SIDE, LimbTuning.HEAD_THROW_UP, Math.sin(angle) * LimbTuning.HEAD_THROW_SIDE)
                .add(body.getDeltaMovement().scale(LimbTuning.CARRIED_MOTION));
        spawnHead(body, frame.toWorld(new Vector3f(SeveredLimb.HEAD_CENTER).add(0.0F, LimbBodies.torsoTop(body), 0.0F)), motion, frame.bodyYaw(), lifetime);
    }

    /**
     * The head a grabber tore off, thrown away from their hand: where it was then, its pull
     * {@code pullPixels} along {@link GrabGeometry#pullDirection} from the neck of the body placed as
     * {@code frame} and let down by {@code dropPixels}, carried along with the grabber's {@code carried} motion.
     */
    static void throwHead(LivingEntity body, BodyFrame frame, float pullPixels, float dropPixels, Vec3 carried) {
        Vector3f center = new Vector3f(GrabGeometry.pullDirection(Limb.HEAD)).mul(pullPixels).add(SeveredLimb.HEAD_CENTER).add(0.0F, dropPixels + LimbBodies.torsoTop(body), 0.0F);
        Vec3 motion = GrabGeometry.toWorldDirection(frame, GrabGeometry.headThrowDirection()).normalize()
                .scale(GrabTuning.HEAD_THROW_SPEED)
                .add(0.0, GrabTuning.HEAD_THROW_UP, 0.0)
                .add(carried.scale(LimbTuning.CARRIED_MOTION));
        spawnHead(body, frame.toWorld(center), motion, frame.bodyYaw(), ServerConfig.severedLimbTicks());
    }

    private static void spawnHead(LivingEntity body, Vec3 center, Vec3 motion, float bodyYaw, int lifetime) {
        Level level = body.level();
        Vec3 at = center.subtract(0.0, SeveredLimb.halfThickness(Limb.HEAD), 0.0);
        SeveredLimb head = SeveredLimb.create(level, body, Limb.HEAD, at, motion, bodyYaw, lifetime);
        if (!level.noCollision(head)) head.setPos(body.getX(), at.y, body.getZ());
        level.addFreshEntity(head);
    }

    /**
     * {@code entity} has just lost its head ({@code grabber}'s doing, if not null). A player: another mod
     * may hear of it ({@link LimbRules}), and it kills them unless a rule or the server setting says
     * otherwise ({@link DecapitationDeaths}). A living mob dies of it, killed by the grabber; an armour
     * stand stands on.
     */
    static void decapitated(LivingEntity entity, @Nullable ServerPlayer grabber) {
        if (entity instanceof ServerPlayer player) {
            LimbRules.decapitated(player);
            DecapitationDeaths.onDecapitated(player);
            return;
        }
        BodyKind kind = LimbBodies.kind(entity);
        if (kind == null || !kind.isAlive() || !entity.isAlive() || !(entity.level() instanceof ServerLevel level)) return;
        //? if >=26.1 {
        /*if (grabber != null) entity.setLastHurtByPlayer(grabber, LAST_HURT_TICKS);
        entity.kill(level);
        *///?} else {
        if (grabber != null) entity.setLastHurtByPlayer(grabber);
        entity.kill();
        //?}
    }

    /**
     * {@code entity} has been split in half by {@code grabber} (its halves are the clients' to draw): a
     * player dies of it, the grabber credited ({@link ModDamage#SPLIT_IN_HALF}); a mob, or an armour stand,
     * is killed by them.
     */
    static void splitInHalf(LivingEntity entity, ServerPlayer grabber) {
        if (entity instanceof ServerPlayer player) {
            ModDamage.kill(player, ModDamage.SPLIT_IN_HALF, grabber, ModDamage.SPLIT_APART);
            return;
        }
        if (!entity.isAlive() || !(entity.level() instanceof ServerLevel level)) return;
        //? if >=26.1 {
        /*entity.setLastHurtByPlayer(grabber, LAST_HURT_TICKS);
        entity.kill(level);
        *///?} else {
        entity.setLastHurtByPlayer(grabber);
        entity.kill();
        //?}
    }

    private static double spread(RandomSource random) {
        return (random.nextDouble() * 2.0 - 1.0) * LimbTuning.THROW_SPREAD;
    }
}
