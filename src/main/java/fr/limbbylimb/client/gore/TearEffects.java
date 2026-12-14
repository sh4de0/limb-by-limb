package fr.limbbylimb.client.gore;

import fr.limbbylimb.client.ClientConfig;
import fr.limbbylimb.limb.Limb;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The moment a limb (or the head) is torn off, as this client sees it (the server said so: {@code LimbByLimbClient}):
 * tearing, wet and cracking sounds, the body jolting away from the wound, and with gore on, a burst of
 * blood and bits of flesh out of the joint, a red flash, and the wound bleeding a while
 * ({@link Blood}). The torn-off limb itself is the server's ({@code limb.SeveredLimb}).
 */
public final class TearEffects {

    /** A jolt under way: when it started (in the entity's own ticks) and which way it leans (1: to the left). */
    private record Jolt(int startTick, float lean) {}

    private static final Map<Integer, Jolt> JOLTS = new HashMap<>();

    private TearEffects() {}

    /** The server tore {@code limbs} off {@code player}: shown if this client sees that player. */
    public static void onTorn(UUID player, Set<Limb> limbs) {
        ClientLevel level = Minecraft.getInstance().level;
        Player entity = level == null ? null : level.getPlayerByUUID(player);
        if (entity != null && !limbs.isEmpty()) tear(entity, limbs);
    }

    /** Shows {@code limbs} torn off {@code entity}, now. */
    public static void tear(LivingEntity entity, Set<Limb> limbs) {
        boolean gore = ClientConfig.gore();
        Vector3f direction = new Vector3f();
        Vec3 carried = entity.position().subtract(entity.xo, entity.yo, entity.zo);
        float lean = 0.0F;
        for (Limb limb : limbs) {
            Vec3 at = Blood.wound(entity, limb, 1.0F, direction);
            sounds(entity, at, gore);
            if (gore) {
                Blood.burst(at, new Vec3(direction), carried, GoreTuning.BURST_DROPS, GoreTuning.BURST_BITS);
                Blood.bleed(entity, limb);
            }
            // Away from a torn arm, towards a missing leg (the body loses its support there); a head jolts it back only.
            if (!limb.isHead()) lean += (limb.isRight() ? 1.0F : -1.0F) * (limb.isArm() ? 1.0F : -0.6F);
        }
        JOLTS.put(entity.getId(), new Jolt(entity.tickCount, Mth.clamp(lean, -1.0F, 1.0F)));
        if (gore) entity.animateHurt(0.0F);
    }

    private static void sounds(LivingEntity entity, Vec3 at, boolean gore) {
        play(entity, at, SoundEvents.PLAYER_HURT, 1.0F, 0.85F);
        play(entity, at, SoundEvents.TURTLE_EGG_CRACK, 1.0F, 0.55F);
        if (gore) {
            play(entity, at, SoundEvents.HONEY_BLOCK_BREAK, 1.0F, 0.5F);
            play(entity, at, SoundEvents.SLIME_BLOCK_BREAK, 0.9F, 0.6F);
        } else {
            play(entity, at, SoundEvents.WOOL_BREAK, 1.0F, 0.8F);
        }
    }

    private static void play(LivingEntity entity, Vec3 at, SoundEvent sound, float volume, float pitch) {
        entity.level().playLocalSound(at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch, false);
    }

    /**
     * The body's jolt for entity {@code entityId} at {@code ageInTicks} (its tick count plus the partial
     * tick), in degrees: {@code roll} (positive: leaning to its left) and {@code pitch} (positive: back).
     * False when it is not jolting.
     */
    public static boolean jolt(int entityId, float ageInTicks, float[] rollPitch) {
        Jolt jolt = JOLTS.get(entityId);
        if (jolt == null) return false;
        float t = ageInTicks - jolt.startTick();
        if (t < 0 || t > GoreTuning.JOLT_TICKS) {
            if (t > GoreTuning.JOLT_TICKS) JOLTS.remove(entityId);
            return false;
        }
        // A damped swing: kicked away at once, swaying back once or twice.
        float swing = (float) Math.exp(-t / GoreTuning.JOLT_DAMPING_TICKS) * Mth.sin(Mth.TWO_PI * t / GoreTuning.JOLT_PERIOD_TICKS);
        rollPitch[0] = GoreTuning.JOLT_ROLL_DEGREES * jolt.lean() * swing;
        rollPitch[1] = GoreTuning.JOLT_PITCH_DEGREES * Math.abs(swing);
        return true;
    }

    /** Leaving the world. */
    public static void clear() {
        JOLTS.clear();
    }
}
