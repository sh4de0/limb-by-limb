package fr.limbbylimb.server;

import fr.limbbylimb.config.ConfigFile;

/**
 * The server's settings, {@code config/limbbylimb-server.properties} (the integrated server's in single
 * player). Read when first needed, then again whenever the file changes.
 */
public final class ServerConfig {

    private static final String SEVERED_LIMB_SECONDS = "severed_limb_seconds";
    private static final String ALLOW_GRABBING = "allow_grabbing";
    private static final String GRAB_LONG_ARMS = "grab_long_arms";
    private static final String DECAPITATION_KILLS = "decapitation_kills";
    private static final ConfigFile FILE = new ConfigFile("limbbylimb-server", "Limb by Limb, server settings.")
            .define(SEVERED_LIMB_SECONDS, "60", "Seconds a torn-off limb lies on the ground before it sinks away (1 to 3600).")
            .define(ALLOW_GRABBING, "true", "Whether players can grab each other, lift the one held and tear their limbs off (true or false).")
            .define(GRAB_LONG_ARMS, "true", "Whether a grabber's arms grow long while holding someone, who is held further away and seen whole (true or false).")
            .define(DECAPITATION_KILLS, "true", "Whether losing the head kills (true), once a grabber who tore it off is done with it, or the player lives on headless until they respawn (false).");

    private ServerConfig() {}

    public static int severedLimbTicks() {
        return FILE.getInt(SEVERED_LIMB_SECONDS, 1, 3600) * 20;
    }

    public static boolean allowGrabbing() {
        return FILE.getBoolean(ALLOW_GRABBING);
    }

    public static boolean grabLongArms() {
        return FILE.getBoolean(GRAB_LONG_ARMS);
    }

    public static boolean decapitationKills() {
        return FILE.getBoolean(DECAPITATION_KILLS);
    }
}
