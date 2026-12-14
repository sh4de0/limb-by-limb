package fr.limbbylimb.client;

import fr.limbbylimb.config.ConfigFile;

/**
 * This client's own settings, {@code config/limbbylimb-client.properties}: what each player chooses to
 * see, whatever the server. Read when first needed, then again whenever the file changes; written by
 * the settings screen ({@code client.config.SettingsScreen}).
 */
public final class ClientConfig {

    private static final String GORE = "gore";
    private static final String FIRST_PERSON_BODY = "first_person_body";
    private static final ConfigFile FILE = new ConfigFile("limbbylimb-client", "Limb by Limb, client settings.")
            .define(GORE, "true", "Torn-off limbs with blood, flesh and bone (true), or bloodless, with no red at all (false).")
            .define(FIRST_PERSON_BODY, "true", "Whether you see your own body when looking down in first person (true or false; its key switches it until the next change here).");

    private ClientConfig() {}

    public static boolean gore() {
        return FILE.getBoolean(GORE);
    }

    public static void setGore(boolean gore) {
        FILE.set(GORE, Boolean.toString(gore));
    }

    public static boolean firstPersonBody() {
        return FILE.getBoolean(FIRST_PERSON_BODY);
    }

    public static void setFirstPersonBody(boolean shown) {
        FILE.set(FIRST_PERSON_BODY, Boolean.toString(shown));
    }
}
