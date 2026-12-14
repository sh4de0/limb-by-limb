package fr.limbbylimb.client.limb;

import fr.limbbylimb.limb.Limb;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Whether a player (or a mob that can lose its limbs) still has a limb: the single source of that fact
 * for the posing and the drawing, as the server last said ({@code network.LimbStatePayload}, received by
 * {@code LimbByLimbClient}). Kept by UUID, so that it survives the new entity a respawn or a change of
 * dimension makes. Anyone the server never named (every player on a server without the mod, mannequins)
 * has all four limbs; a mob the server forgets is sent whole again. Game thread only.
 */
public final class LimbPresence {

    private static final Map<UUID, Set<Limb>> MISSING = new HashMap<>();

    private LimbPresence() {}

    public static boolean isPresent(Entity player, Limb limb) {
        Set<Limb> missing = MISSING.get(player.getUUID());
        return missing == null || !missing.contains(limb);
    }

    /** What the server says {@code player} is missing now; returns the limbs missing that were not before. */
    public static Set<Limb> set(UUID player, Set<Limb> missing) {
        Set<Limb> before = MISSING.get(player);
        EnumSet<Limb> lost = missing.isEmpty() ? EnumSet.noneOf(Limb.class) : EnumSet.copyOf(missing);
        if (before != null) lost.removeAll(before);
        if (missing.isEmpty()) MISSING.remove(player);
        else MISSING.put(player, EnumSet.copyOf(missing));
        return lost;
    }

    /** The living body named {@code id} in this client's world, null if this client does not see it. */
    @Nullable
    public static LivingEntity body(ClientLevel level, UUID id) {
        //? if >=26.1 {
        /*return level.getEntity(id) instanceof LivingEntity living ? living : null;
        *///?} else {
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && id.equals(entity.getUUID())) return living;
        }
        return null;
        //?}
    }

    /** Leaving the server: what it said no longer holds. */
    public static void clear() {
        MISSING.clear();
    }
}
