package fr.limbbylimb.api;

import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Server-side rules another mod can lay over this one's, without this mod knowing it: a game mode decides
 * who may grab whom, how long a hold may last, and what losing a head does. Without any, this mod's own
 * settings decide ({@code allow_grabbing}), and a player lives on without a head until they respawn.
 *
 * <p>Set once at startup, from the other mod's common entry point; read on the server thread only.
 */
public final class LimbRules {

    /** A rule's answer: allow or deny outright, or leave it to this mod's own settings. */
    public enum Verdict { ALLOW, DENY, DEFAULT }

    @FunctionalInterface
    public interface GrabRule {
        /** May {@code grabber} grab {@code victim} (both checked alive, in the same world, in reach)? */
        Verdict test(ServerPlayer grabber, ServerPlayer victim);
    }

    private static GrabRule grabRule = (grabber, victim) -> Verdict.DEFAULT;
    private static GrabRule keepHoldingRule = (grabber, held) -> Verdict.DEFAULT;
    private static final List<Consumer<ServerPlayer>> DECAPITATION_LISTENERS = new ArrayList<>();

    private LimbRules() {}

    /** Who may grab whom. A rule that denies may tell the grabber why (an action bar message). */
    public static void setGrabRule(GrabRule rule) {
        grabRule = rule;
    }

    /** Checked every tick of a hold: a denial lets go (a tear under way is not cut short by the game). */
    public static void setKeepHoldingRule(GrabRule rule) {
        keepHoldingRule = rule;
    }

    /** Called on the server thread when a player has just lost their head, by any means. */
    public static void onDecapitated(Consumer<ServerPlayer> listener) {
        DECAPITATION_LISTENERS.add(listener);
    }

    public static Verdict mayGrab(ServerPlayer grabber, ServerPlayer victim) {
        return grabRule.test(grabber, victim);
    }

    public static Verdict mayKeepHolding(ServerPlayer grabber, ServerPlayer held) {
        return keepHoldingRule.test(grabber, held);
    }

    public static void decapitated(ServerPlayer player) {
        for (Consumer<ServerPlayer> listener : DECAPITATION_LISTENERS) listener.accept(player);
    }
}
