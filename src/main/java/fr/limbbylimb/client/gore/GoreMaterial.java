package fr.limbbylimb.client.gore;

import fr.limbbylimb.LimbByLimb;
import net.minecraft.resources.ResourceLocation;

/**
 * The tiles of the mod's gore texture, {@code textures/entity/gore.png} (64 by 64 texels), made by
 * {@code tools/gore_textures.py}: keep both in step.
 */
public enum GoreMaterial {
    FLESH(0, 0, 32, 16),
    FLESH_DARK(32, 0, 32, 16),
    FAT(0, 16, 16, 16),
    SINEW(16, 16, 16, 16),
    BONE(32, 16, 16, 16),
    MARROW(48, 16, 16, 16),
    BLOOD(0, 32, 16, 16),
    CLOT(16, 32, 16, 16),
    WOUND_EDGE(32, 32, 16, 16),
    VERTEBRA(48, 32, 16, 16),
    DISC(0, 48, 16, 16),
    CAVITY(16, 48, 16, 16);

    public static final ResourceLocation TEXTURE = LimbByLimb.id("textures/entity/gore.png");
    /** Splatters on blocks and blood run down the body: {@code textures/entity/blood_splatter.png}, 64 by 32. */
    public static final ResourceLocation SPLATTER_TEXTURE = LimbByLimb.id("textures/entity/blood_splatter.png");
    public static final int SPLATTER_VARIANTS = 7;
    public static final float TEXTURE_SIZE = 64.0F;

    private final int u;
    private final int v;
    private final int width;
    private final int height;

    GoreMaterial(int u, int v, int width, int height) {
        this.u = u;
        this.v = v;
        this.width = width;
        this.height = height;
    }

    /** Left edge of the tile, texels. */
    public int u() {
        return u;
    }

    public int v() {
        return v;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    /** The texels of splatter {@code variant} (0 to {@link #SPLATTER_VARIANTS} - 1): u, v, size, in the 64 by 32 sheet. */
    public static int[] splatter(int variant) {
        return new int[] {variant % 4 * 16, variant / 4 * 16, 16};
    }

    /** The texels of a blood run (0 or 1), 8 wide and 16 high, in the splatter sheet. */
    public static int[] run(int variant) {
        return new int[] {48 + 8 * (variant & 1), 16, 8, 16};
    }
}
