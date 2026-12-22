package fr.limbbylimb.client.grab;

import fr.limbbylimb.grab.GrabTuning;
import fr.limbbylimb.limb.Limb;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * How a body moves as it is split in half, {@code time} ticks after the split began: how far its halves
 * are bent apart ({@link #pose}, from what the tear is doing, {@link SplitTear}), how they fall, slap the
 * ground and settle, how its limbs react and trail behind them ({@link #limb}), how the grabber's hands
 * slip on its skull ({@link #slip}). Pure functions of time and of the body's seed: the same on every
 * client, at any frame rate. Read by {@link GrabScene}.
 */
final class SplitMotion {

    private SplitMotion() {}

    /** How the body of {@code seed}, the top of its torso at {@code shift} (model pixels), is bent apart at {@code time}. */
    static SplitPose pose(float time, int seed, float shift) {
        float sinceTear = time - GrabTuning.SPLIT_TEAR_TICK;
        SplitTear tear = SplitTear.at(sinceTear);
        float torn = tear.hinge() - SplitPose.TOP;
        // The halves open as the tear goes down, further while the body holds (shaking), and spring back as it gives.
        float strain = sinceTear < 0.0F ? 0.0F : tear.strain();
        float recoil = GrabAnimationTuning.SPLIT_RECOIL * (float) Math.exp(-tear.sinceGive() / GrabAnimationTuning.SPLIT_RECOIL_DAMPING)
                * Mth.sin(Mth.TWO_PI * tear.sinceGive() / GrabAnimationTuning.SPLIT_RECOIL_PERIOD);
        float tremble = GrabAnimationTuning.SPLIT_TREMBLE * strain * GrabScene.wave(time, 2.6F);
        float open = GrabAnimationTuning.SPLIT_TIP * GrabScene.smooth(torn / (SplitPose.CROTCH - SplitPose.TOP) / GrabAnimationTuning.SPLIT_TIP_SHARE)
                + GrabAnimationTuning.SPLIT_STRAIN_TIP * strain + recoil + tremble;
        float tip = Math.max(0.0F, Math.min(open, torn / (2.0F * GrabAnimationTuning.SPLIT_MIN_RADIUS)));
        float falling = time - GrabTuning.SPLIT_APART_TICK;
        if (falling > 0.0F) {
            tip = Mth.lerp(GrabScene.smooth(falling / GrabAnimationTuning.SPLIT_IMPACT_TICKS), tip, GrabAnimationTuning.SPLIT_REST_TIP);
            // The heads whip down as the halves hit the ground, and come back.
            float since = falling - GrabAnimationTuning.SPLIT_IMPACT_TICKS;
            if (since > 0.0F) {
                tip += GrabAnimationTuning.SPLIT_WHIP * Mth.sin(Mth.PI * Math.min(1.0F, since / GrabAnimationTuning.SPLIT_WHIP_TICKS));
            }
        }
        return new SplitPose(shift, tear.hinge(), tear.crack(), tip, fall(time, 1.0F, seed), fall(time, -1.0F, seed),
                time >= GrabTuning.SPLIT_LAID_TICK, seed, time);
    }

    /** When the half of {@code side} hits the ground (ticks since the split began): one a little after the other. */
    static float impact(float side, int seed) {
        return GrabTuning.SPLIT_APART_TICK + delay(side, seed) + GrabAnimationTuning.SPLIT_IMPACT_TICKS;
    }

    private static float delay(float side, int seed) {
        return side * SplitPose.noise(seed, 1) > 0.0F ? 0.0F : GrabAnimationTuning.SPLIT_FALL_DELAY;
    }

    /** How far the half of {@code side} has fallen to its side (radians): slowly at first, then all its weight, a bounce, a smaller one, still. */
    private static float fall(float time, float side, int seed) {
        float rest = GrabAnimationTuning.SPLIT_FALL_ANGLE;
        float t = time - GrabTuning.SPLIT_APART_TICK - delay(side, seed);
        if (t <= 0.0F) return 0.0F;
        float since = t - GrabAnimationTuning.SPLIT_IMPACT_TICKS;
        if (since < 0.0F) return rest * (float) Math.pow(t / GrabAnimationTuning.SPLIT_IMPACT_TICKS, 2.2);
        float first = GrabAnimationTuning.SPLIT_BOUNCE_TICKS;
        if (since < first) return rest - GrabAnimationTuning.SPLIT_BOUNCE * Mth.sin(Mth.PI * since / first);
        float second = 0.6F * first;
        if (since < first + second) return rest - 0.25F * GrabAnimationTuning.SPLIT_BOUNCE * Mth.sin(Mth.PI * (since - first) / second);
        return rest;
    }

    /** How limp the body has gone (0 to 1): as the tear comes down past the neck. */
    static float limp(float time) {
        float hinge = SplitTear.at(time - GrabTuning.SPLIT_TEAR_TICK).hinge();
        return GrabScene.smooth((hinge - GrabAnimationTuning.SPLIT_LIMP_FROM) / GrabAnimationTuning.SPLIT_LIMP_OVER);
    }

    /**
     * {@code limb}'s own motion ({@code rotation}, radians, on top of its half's turn: it dangles or
     * thrashes already) brought to the split of {@code pose}: the legs braced, jerking as the body gives
     * way; the arms hanging down limp from the halves, trailing behind them as they swing and fall; all of
     * them lying loosely in the end.
     */
    static void limb(Limb limb, SplitPose pose, float shift, Vector3f rotation) {
        float time = pose.time();
        int seed = pose.seed();
        float side = limb.isRight() ? -1.0F : 1.0F;
        float limp = limp(time);
        float fallen = GrabScene.smooth((time - impact(side, seed) + GrabAnimationTuning.SPLIT_IMPACT_TICKS) / GrabAnimationTuning.SPLIT_IMPACT_TICKS);
        // Which limb of the two lies forwards, and how far.
        float forwards = (limb.isArm() ? 1.0F : -1.0F) * side * Math.signum(SplitPose.noise(seed, 2));
        float still = 1.0F - GrabScene.smooth((time - GrabTuning.SPLIT_LAID_TICK + 3.0F) / 3.0F);
        if (!limb.isArm()) {
            float stood = GrabScene.smooth(time / GrabTuning.SPLIT_LOWER_TICKS);
            SplitTear tear = SplitTear.at(time - GrabTuning.SPLIT_TEAR_TICK);
            float jerk = (float) Math.exp(-tear.sinceGive() / 1.5F) * Mth.sin(Mth.PI * Math.min(4.0F, tear.sinceGive()) / 2.0F);
            float kick = GrabAnimationTuning.SPLIT_LEG_JERK * jerk * (1.0F - fallen) * SplitPose.noise(seed + 3, tear.stage() * 2 + (limb.isRight() ? 1 : 0));
            // Braced against the pull while alive: the knees give, shaking.
            float brace = GrabAnimationTuning.SPLIT_LEG_BRACE * tear.strain() * (1.0F - limp) * (GrabScene.wave(time, 0.7F) * 0.5F + side);
            rotation.mul(1.0F - stood).add(Mth.DEG_TO_RAD * (kick + brace
                    - GrabAnimationTuning.SPLIT_LEG_REST * (forwards + 0.3F) * fallen), 0.0F, 0.0F);
            return;
        }
        float shoulder = limb.pivot().y() + shift;
        float turn = pose.turn(side, shoulder);
        float before = pose(time - GrabAnimationTuning.SPLIT_TRAIL_TICKS, seed, shift).turn(side, shoulder);
        float trail = Mth.clamp(GrabAnimationTuning.SPLIT_TRAIL * (before - turn), -0.7F, 0.7F) * limp * still;
        rotation.x = Mth.lerp(fallen, rotation.x, -Mth.DEG_TO_RAD * (forwards > 0.0F ? GrabAnimationTuning.SPLIT_ARM_REST : -0.5F * GrabAnimationTuning.SPLIT_ARM_REST));
        // Limp, it hangs straight down whatever the half's turn, until the half lies on it.
        rotation.z = Mth.lerp(fallen, rotation.z - GrabAnimationTuning.SPLIT_ARM_HANG * limp * turn, 0.0F) + trail;
    }

    /**
     * How far {@code arm}'s hand has slipped up the skull (0 to 1) as it strains at it: it slides, then
     * takes hold again, each hand in its turn.
     */
    static float slip(Limb arm, float time) {
        float at = GrabTuning.SPLIT_TEAR_TICK + (arm.isRight() ? GrabAnimationTuning.SPLIT_SLIP_RIGHT : GrabAnimationTuning.SPLIT_SLIP_LEFT);
        float since = time - at;
        return GrabScene.smooth(since) * (1.0F - GrabScene.smooth((since - 1.5F) / GrabAnimationTuning.SPLIT_REGRIP_TICKS));
    }
}
