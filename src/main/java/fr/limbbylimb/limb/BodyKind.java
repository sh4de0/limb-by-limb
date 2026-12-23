package fr.limbbylimb.limb;

/**
 * What a body that can lose its limbs is made of ({@link LimbBodies#kind}): what its wounds show, what a
 * tear sounds like, and what losing its head does. Common: the server decides the deaths, the clients
 * draw and play the rest; a torn-off limb carries its body's kind ({@link SeveredLimb#bodyKind}).
 */
public enum BodyKind {
    /** Players, zombies, piglins, illagers, endermen: they bleed, and a torn-off head pulls the spine out. */
    FLESH(true, true, true),
    /** Skeletons, bone through and through: no blood, broken bone and bone shards; the head pulls the spine out. */
    BONE(false, true, true),
    /** Armour stands, wooden sticks: splinters, no spine, nothing to kill. */
    WOOD(false, false, false),
    /** Creepers, a leafy husk full of gunpowder: it stretches and tears like flesh, but powder pours out of it; no spine. */
    POWDER(false, true, false);

    private final boolean bleeds;
    private final boolean alive;
    private final boolean spine;

    BodyKind(boolean bleeds, boolean alive, boolean spine) {
        this.bleeds = bleeds;
        this.alive = alive;
        this.spine = spine;
    }

    /** Whether its wounds are flesh: blood, bone and sinew (with the client's gore setting on). */
    public boolean bleeds() {
        return bleeds;
    }

    /** Whether it lives, so dies without its head (players aside: {@code api.LimbRules}). */
    public boolean isAlive() {
        return alive;
    }

    /** Whether a spine comes out with its head. */
    public boolean hasSpine() {
        return spine;
    }

    /** Whether it stretches before it tears, instead of cracking. */
    public boolean isSoft() {
        return this == FLESH || this == POWDER;
    }
}
