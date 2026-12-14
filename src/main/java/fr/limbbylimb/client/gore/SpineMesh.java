package fr.limbbylimb.client.gore;

import fr.limbbylimb.client.gore.GoreFaces.SkinBox;
import fr.limbbylimb.limb.LimbTuning;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One vertebra of the spine a torn-off head pulls out, as quads ready to draw, in its own space: model
 * pixels, its middle at the origin, y along the spine towards the pelvis, z to the back. The body of the
 * vertebra, its spinous process pointing back, a transverse process either side, and below it the disc
 * that joins it to the next; the vertebrae grow wider down the spine. The first carries shreds of the
 * neck, some others lumps of flesh; the last ends in torn meat and the spinal cord hanging out. Each is
 * drawn turned as its link of the chain ({@link Spine}) by {@code mc26.HeadRenderer}. Built once per
 * vertebra, variant and gore setting, then cached.
 *
 * <p>Without gore, the same shapes in the colours of the player's chin (their skin), darker: no bone, no
 * red ({@link TornMesh.Layer#SKIN}); with gore, the gore texture ({@link TornMesh.Layer#GORE}).
 */
public final class SpineMesh {

    private record Key(int index, int seed, boolean gore) {}

    private static final Map<Key, List<TornMesh.Quad>> CACHE = new HashMap<>();
    private static final int MAX_CACHED = 256;
    /** Without gore, the chin's texels, darker. */
    private static final SkinBox CHIN = new SkinBox(-4.0F, -8.0F, -4.0F, 4.0F, 0.0F, 4.0F, 0, 0, 8.0F, 8.0F, 8.0F);
    private static final float PLAIN_SHADE = 0.62F;

    private SpineMesh() {}

    /**
     * @param index the vertebra, from 0 under the skull to {@link LimbTuning#SPINE_VERTEBRAE} - 1
     * @param seed  the variant, the same on every client (from the player's UUID)
     */
    public static List<TornMesh.Quad> of(int index, int seed, boolean gore) {
        if (CACHE.size() > MAX_CACHED) CACHE.clear();
        return CACHE.computeIfAbsent(new Key(index, seed, gore), key -> new Builder(key).build());
    }

    private static final class Builder {

        private final int index;
        private final boolean gore;
        private final boolean last;
        private final RandomSource random;
        private final float size;
        private final List<TornMesh.Quad> quads = new ArrayList<>();

        Builder(Key key) {
            index = key.index();
            gore = key.gore();
            last = index == LimbTuning.SPINE_VERTEBRAE - 1;
            random = RandomSource.create(key.seed() * 131L + index);
            size = 0.85F + 0.3F * index / (LimbTuning.SPINE_VERTEBRAE - 1);
        }

        List<TornMesh.Quad> build() {
            float half = LimbTuning.SPINE_PITCH / 2.0F;
            float body = 0.36F;
            // The body, its round end plates bone; the arch and its spinous process behind, slanting down.
            box(-0.8F * size, 0.8F * size, -body, body, -0.75F * size, 0.45F * size, GoreMaterial.VERTEBRA, GoreMaterial.BONE, 1.0F);
            box(-0.28F, 0.28F, -0.15F, body + 0.2F, 0.45F * size, 0.45F * size + 1.05F * size, GoreMaterial.BONE, GoreMaterial.BONE, 0.95F);
            for (float side : new float[] {-1.0F, 1.0F}) {
                float inner = 0.8F * size;
                float outer = inner + 0.6F * size;
                box(side < 0 ? -outer : inner, side < 0 ? -inner : outer, -0.2F, 0.2F, 0.0F, 0.55F * size, GoreMaterial.BONE, GoreMaterial.BONE, 0.9F);
            }
            if (!last) {
                // The disc, filling the gap to the next vertebra (a little into it, so that a bend shows no gap).
                box(-0.7F * size, 0.7F * size, body, LimbTuning.SPINE_PITCH - body, -0.68F * size, 0.38F * size, GoreMaterial.DISC, GoreMaterial.DISC, 1.0F);
            }
            if (!gore) return quads;
            if (index == 0) {
                // Shreds of the neck, still on the first vertebra.
                lump(-half, 0.9F);
                lump(-half + 0.2F, 0.7F);
            } else if (random.nextFloat() < 0.4F) {
                lump(random.nextFloat() * body * 2.0F - body, 0.45F + 0.35F * random.nextFloat());
            }
            if (last) tornEnd(body);
            return quads;
        }

        /** A lump of flesh stuck on a side of the vertebra at {@code y} along it. */
        private void lump(float y, float side) {
            float angle = random.nextFloat() * (float) Math.PI * 2.0F;
            float reach = 0.8F * size;
            float cx = (float) Math.cos(angle) * reach;
            float cz = (float) Math.sin(angle) * reach * 0.8F - 0.15F;
            GoreMaterial material = random.nextFloat() < 0.6F ? GoreMaterial.FLESH : random.nextBoolean() ? GoreMaterial.FLESH_DARK : GoreMaterial.CLOT;
            box(cx - side / 2, cx + side / 2, y - side / 2, y + side / 2, cz - side / 2, cz + side / 2, material, material, 0.95F);
        }

        /** Below the last vertebra: torn meat, strands of sinew, and the spinal cord hanging out. */
        private void tornEnd(float body) {
            box(-0.65F * size, 0.65F * size, body, body + 0.55F, -0.6F * size, 0.35F * size, GoreMaterial.FLESH_DARK, GoreMaterial.CLOT, 0.9F);
            box(-0.2F, 0.2F, body, body + 1.6F, 0.45F, 0.85F, GoreMaterial.SINEW, GoreMaterial.CLOT, 0.85F);
            for (int s = 0; s < 2; s++) {
                float x = (random.nextFloat() - 0.5F) * size;
                float z = (random.nextFloat() - 0.6F) * size;
                box(x, x + 0.25F, body, body + 0.9F + random.nextFloat() * 0.9F, z, z + 0.25F, GoreMaterial.SINEW, GoreMaterial.CLOT, 0.75F);
            }
        }

        /** A box, its sides of one material, its two ends (along the spine) of another. */
        private void box(float xa, float xb, float ya, float yb, float za, float zb, GoreMaterial sides, GoreMaterial ends, float shade) {
            for (Direction direction : Direction.values()) {
                float[][] corners = GoreFaces.corners(direction, xa, xb, ya, yb, za, zb);
                float tint = shade * (direction.getAxis() == Direction.Axis.Y ? 1.0F : 0.92F);
                if (gore) {
                    GoreFaces.goreUv(corners, direction, direction.getAxis() == Direction.Axis.Y ? ends : sides, random);
                    tint *= 0.9F + 0.1F * random.nextFloat();
                } else {
                    GoreFaces.skinUv(corners, CHIN, Direction.UP, Float.NaN);
                    tint *= PLAIN_SHADE;
                }
                quads.add(new TornMesh.Quad(corners, new Vector3f(direction.getStepX(), direction.getStepY(), direction.getStepZ()), GoreFaces.grey(tint)));
            }
        }
    }
}
