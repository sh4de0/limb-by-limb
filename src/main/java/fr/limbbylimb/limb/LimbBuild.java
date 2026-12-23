package fr.limbbylimb.limb;

/**
 * How thick and long a body's limbs and head are (model pixels), for the physics of what is torn off it ({@link LimbRagdoll}),
 * on both sides: the models themselves are known to the clients only, which draw the piece resting on what they
 * really see of it ({@code client.gore.SeveredLimbDrawing}).
 */
public enum LimbBuild {
    /** Players, and most mobs. */
    PLAYER(4.0F, 12.0F, 12.0F, 8.0F),
    SKELETON(2.0F, 12.0F, 12.0F, 8.0F),
    ENDERMAN(2.0F, 30.0F, 30.0F, 8.0F),
    ARMOR_STAND(2.0F, 12.0F, 11.0F, 2.0F),
    SPIDER(2.0F, 16.0F, 16.0F, 8.0F);

    /** Length of a player's limb. */
    private static final float PLAYER_LENGTH = 12.0F;
    /** Height of a head's middle, down from the neck. */
    static final float HEAD_MIDDLE = -4.0F;

    private final float thickness;
    private final float armLength;
    private final float legLength;
    private final float headWidth;

    LimbBuild(float thickness, float armLength, float legLength, float headWidth) {
        this.thickness = thickness;
        this.armLength = armLength;
        this.legLength = legLength;
        this.headWidth = headWidth;
    }

    public static LimbBuild byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : PLAYER;
    }

    float thickness() {
        return thickness;
    }

    float headWidth() {
        return headWidth;
    }

    private float length(Limb limb) {
        return limb.isArm() ? armLength : legLength;
    }

    /** Heights down from the shoulder or hip pivot: where {@code limb} is torn off, bends and ends. */
    float tearY(Limb limb) {
        return limb.topY() + (limb.tearY() - limb.topY()) * Math.min(1.0F, length(limb) / PLAYER_LENGTH);
    }

    /** The height of a torn-off limb's place ({@link LimbState#place}): its joint, or the middle of one that does not bend, or of a head. */
    public float placeY(Limb limb, boolean bends) {
        return limb.isHead() ? HEAD_MIDDLE : bends ? jointY(limb) : (tearY(limb) + endY(limb)) / 2.0F;
    }

    float jointY(Limb limb) {
        return limb.topY() + (limb.jointY() - limb.topY()) * length(limb) / PLAYER_LENGTH;
    }

    float endY(Limb limb) {
        return limb.topY() + length(limb);
    }
}
