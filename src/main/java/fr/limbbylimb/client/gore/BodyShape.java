package fr.limbbylimb.client.gore;

import fr.limbbylimb.client.gore.GoreFaces.SkinBox;
import fr.limbbylimb.limb.Limb;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The boxes of a body the gore is cut out of ({@link TornMesh}, {@link SpineMesh}): each limb's, in its
 * own space (model pixels, y down from its pivot) with its place in the texture, the head's and its hat's,
 * and for a mob the head's whole model (snout, ears, nose: what a severed head shows). A player's are
 * vanilla's player model ({@link #player}); a mob's are read from its model ({@code mc26.ModelShapes}),
 * one per model, so that the same model always gives the same shape (the meshes are cached by it).
 */
public final class BodyShape {

    /**
     * A limb's box (its outer layer around it, if the body has one): across x from {@code x0} to
     * {@code x1}, z from {@code z0} to {@code z1}, down from {@code top} (the shoulder or hip) to
     * {@code bottom} (the hand or foot).
     */
    public record LimbBox(float x0, float x1, float z0, float z1, float top, float bottom, SkinMap skin, @Nullable SkinMap outer) {

        /**
         * Where {@code limb} gives way when torn off: as far down from its top as a player's ({@link Limb#tearY}),
         * or as far in proportion on a limb shorter than a player's.
         */
        public float tearY(Limb limb) {
            float length = bottom - top;
            return top + (limb.tearY() - limb.topY()) * Math.min(1.0F, length / PLAYER_LIMB_LENGTH);
        }
    }

    private static final float PLAYER_LIMB_LENGTH = 12.0F;
    private static final float SHELL = 0.25F;

    private static final BodyShape PLAYER_WIDE = buildPlayer(false);
    private static final BodyShape PLAYER_SLIM = buildPlayer(true);

    private final Map<Limb, LimbBox> limbs;
    private final SkinMap head;
    @Nullable
    private final SkinMap hat;
    @Nullable
    private final List<TornMesh.Quad> headModel;
    private final float torsoHalfWidth;

    public BodyShape(Map<Limb, LimbBox> limbs, SkinMap head, @Nullable SkinMap hat, @Nullable List<TornMesh.Quad> headModel,
                     float torsoHalfWidth) {
        this.limbs = new EnumMap<>(limbs);
        this.head = head;
        this.hat = hat;
        this.headModel = headModel;
        this.torsoHalfWidth = torsoHalfWidth;
    }

    /** A player's body, with slim (3 pixels) or wide (4 pixels) arms. */
    public static BodyShape player(boolean slim) {
        return slim ? PLAYER_SLIM : PLAYER_WIDE;
    }

    private static BodyShape buildPlayer(boolean slim) {
        Map<Limb, LimbBox> limbs = new EnumMap<>(Limb.class);
        for (Limb limb : Limb.LIMBS) {
            float width = limb.isArm() && slim ? 3.0F : 4.0F;
            float x0 = limb.isArm() ? (limb.isRight() ? 1.0F - width : -1.0F) : -2.0F;
            float x1 = x0 + width;
            float top = limb.topY();
            float bottom = top + PLAYER_LIMB_LENGTH;
            int[] skinUv = skinOrigin(limb, false);
            int[] sleeveUv = skinOrigin(limb, true);
            SkinBox skin = new SkinBox(x0, top, -2.0F, x1, bottom, 2.0F, skinUv[0], skinUv[1], width, PLAYER_LIMB_LENGTH, 4.0F);
            SkinBox sleeve = new SkinBox(x0 - SHELL, top - SHELL, -2.0F - SHELL, x1 + SHELL, bottom + SHELL, 2.0F + SHELL,
                    sleeveUv[0], sleeveUv[1], width, PLAYER_LIMB_LENGTH, 4.0F);
            limbs.put(limb, new LimbBox(x0, x1, -2.0F, 2.0F, top, bottom, skin, sleeve));
        }
        return new BodyShape(limbs, new SkinBox(-4.0F, -8.0F, -4.0F, 4.0F, 0.0F, 4.0F, 0, 0, 8.0F, 8.0F, 8.0F),
                new SkinBox(-4.5F, -8.5F, -4.5F, 4.5F, 0.5F, 4.5F, 32, 0, 8.0F, 8.0F, 8.0F), null, 4.0F);
    }

    /** Where the limb's box (or its outer layer's) starts in the 64 by 64 skin. */
    private static int[] skinOrigin(Limb limb, boolean outer) {
        return switch (limb) {
            case RIGHT_ARM -> outer ? new int[] {40, 32} : new int[] {40, 16};
            case LEFT_ARM -> outer ? new int[] {48, 48} : new int[] {32, 48};
            case RIGHT_LEG -> outer ? new int[] {0, 32} : new int[] {0, 16};
            case LEFT_LEG -> outer ? new int[] {0, 48} : new int[] {16, 48};
            case HEAD -> throw new IllegalArgumentException("the head is not a limb's box");
        };
    }

    public LimbBox limb(Limb limb) {
        LimbBox box = limbs.get(limb);
        if (box == null) throw new IllegalArgumentException("not a limb: " + limb);
        return box;
    }

    /** The head's main box: what a neck is coloured from (its underside, the chin) and a severed head's cube. */
    public SkinMap head() {
        return head;
    }

    @Nullable
    public SkinMap hat() {
        return hat;
    }

    /** A mob's head as its model draws it, every box (in the head's space); null for a player's (its {@link #head} and {@link #hat}). */
    @Nullable
    public List<TornMesh.Quad> headModel() {
        return headModel;
    }

    /** Half the torso's width (model pixels): where blood runs down its sides. */
    public float torsoHalfWidth() {
        return torsoHalfWidth;
    }

    /** How wide the neck is: a player's, or half a narrow head (an armour stand's stick). */
    public float neckWidth() {
        return Math.min(GoreTuning.NECK_WIDTH, (head.maxX() - head.minX()) / 2.0F);
    }
}
