package fr.limbbylimb.client;

import fr.limbbylimb.config.ConfigFile;

/**
 * This client's own settings, {@code config/limbbylimb-client.properties}: what each player chooses to
 * see, whatever the server. Read when first needed, then again whenever the file changes.
 */
public final class ClientConfig {

    private static final String GORE = "gore";
    private static final ConfigFile FILE = new ConfigFile("limbbylimb-client", "Limb by Limb, client settings.")
            .define(GORE, "true", "Torn-off limbs with blood, flesh and bone (true), or bloodless, with no red at all (false).");

    private ClientConfig() {}

    public static boolean gore() {
        return FILE.getBoolean(GORE);
    }
}
