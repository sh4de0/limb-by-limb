package fr.limbbylimb.limb;

/**
 * What a body that can lose its limbs is made of ({@link LimbBodies#kind}): what its wounds show, what a
 * tear sounds like, and what losing its head does. Common: the server decides the deaths, the clients
 * draw and play the rest; a torn-off limb carries its body's kind ({@link SeveredLimb#bodyKind}).
 */
public enum BodyKind {
    /** Players, zombies, piglins, illagers, endermen: they bleed, and a torn-off head pulls the spine out. */
    FLESH(true, true),
    /** Skeletons, bone through and through: no blood, broken bone and bone shards; the head pulls the spine out. */
    BONE(false, true),
    /** Armour stands, wooden sticks: splinters, no spine, nothing to kill. */
    WOOD(false, false);

    private final boolean bleeds;
    private final boolean alive;

    BodyKind(boolean bleeds, boolean alive) {
        this.bleeds = bleeds;
        this.alive = alive;
    }

    /** Whether its wounds are flesh: blood, bone and sinew (with the client's gore setting on). */
    public boolean bleeds() {
        return bleeds;
    }

    /** Whether it lives, so has a spine to pull out with the head and dies without it (players aside: {@code api.LimbRules}). */
    public boolean isAlive() {
        return alive;
    }
}
