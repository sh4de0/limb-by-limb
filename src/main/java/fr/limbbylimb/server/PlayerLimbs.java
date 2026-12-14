package fr.limbbylimb.server;

import fr.limbbylimb.limb.BodyFrame;
import fr.limbbylimb.limb.Limb;
import fr.limbbylimb.network.LimbStatePayload;
import fr.limbbylimb.network.ModNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The limbs (and head) each player is missing, held by the server and shared with the clients
 * ({@link LimbStatePayload}), which draw and pose only the limbs present.
 *
 * <p>Lifetime: a player joins whole, gets every limb back when respawning after death (not when coming
 * back from the End, which also respawns), and keeps the state across dimension changes. Nothing is
 * saved: logging out forgets it. A change is sent to the player and to every player in the same world
 * (a superset of those tracking them; clients keep the state by UUID); a player who starts tracking
 * another later gets it then. Clients without the mod are never sent anything. Server thread only.
 */
public final class PlayerLimbs {

    private static final Map<UUID, EnumSet<Limb>> MISSING = new HashMap<>();

    private PlayerLimbs() {}

    public static Set<Limb> missing(ServerPlayer player) {
        EnumSet<Limb> missing = MISSING.get(player.getUUID());
        return missing == null ? EnumSet.noneOf(Limb.class) : EnumSet.copyOf(missing);
    }

    public static boolean isMissing(ServerPlayer player, Limb limb) {
        EnumSet<Limb> missing = MISSING.get(player.getUUID());
        return missing != null && missing.contains(limb);
    }

    /**
     * Tears these limbs off (those already missing stay so): each is thrown off the body
     * ({@link Dismemberment}) and the clients see the tear. Returns whether anything changed.
     */
    public static boolean remove(ServerPlayer player, Collection<Limb> limbs) {
        Set<Limb> missing = missing(player);
        EnumSet<Limb> torn = EnumSet.noneOf(Limb.class);
        for (Limb limb : limbs) if (missing.add(limb)) torn.add(limb);
        if (torn.isEmpty()) return false;
        set(player, missing, true);
        Dismemberment.tear(player, torn);
        if (torn.contains(Limb.HEAD)) Dismemberment.decapitated(player);
        return true;
    }

    /**
     * Tears {@code limb} off by a grabber's pull, the body placed as {@code frame} (held, it faces the
     * grabber whatever its own rotation): a limb is thrown the pull's way ({@link Dismemberment#pulledOff}),
     * the head stays in the grabber's hand ({@code Grabs} throws it later). Returns whether it was there.
     */
    public static boolean pullOff(ServerPlayer player, Limb limb, BodyFrame frame, Vec3 carried) {
        Set<Limb> missing = missing(player);
        if (!missing.add(limb)) return false;
        set(player, missing, true);
        if (limb.isHead()) Dismemberment.decapitated(player);
        else Dismemberment.pulledOff(player, limb, frame, carried);
        return true;
    }

    /** Gives these limbs back; returns whether anything changed. */
    public static boolean restore(ServerPlayer player, Collection<Limb> limbs) {
        Set<Limb> missing = missing(player);
        if (!missing.removeAll(limbs)) return false;
        set(player, missing, false);
        return true;
    }

    /** Joining: the player's own client learns its state (whole, as nothing is kept across logins). */
    static void onJoined(ServerPlayer player) {
        ModNetwork.sendToPlayer(player, payload(player, false));
    }

    /** Respawning: every limb back after a death; the state as it was after leaving the End. */
    static void onRespawned(ServerPlayer player, boolean fromEnd) {
        if (fromEnd) ModNetwork.sendToPlayer(player, payload(player, false));
        else set(player, EnumSet.noneOf(Limb.class), false);
    }

    static void onStartTracking(ServerPlayer watcher, ServerPlayer target) {
        ModNetwork.sendToPlayer(watcher, payload(target, false));
    }

    static void forget(ServerPlayer player) {
        MISSING.remove(player.getUUID());
    }

    /** @param torn whether the limbs newly missing were torn off just now (the clients show it), not just synced */
    private static void set(ServerPlayer player, Set<Limb> missing, boolean torn) {
        if (missing.isEmpty()) MISSING.remove(player.getUUID());
        else MISSING.put(player.getUUID(), EnumSet.copyOf(missing));
        LimbStatePayload payload = payload(player, torn);
        ModNetwork.sendToPlayer(player, payload);
        for (ServerPlayer other : player.serverLevel().players()) {
            if (other != player) ModNetwork.sendToPlayer(other, payload);
        }
    }

    private static LimbStatePayload payload(ServerPlayer player, boolean torn) {
        return new LimbStatePayload(player.getUUID(), missing(player), torn);
    }
}
