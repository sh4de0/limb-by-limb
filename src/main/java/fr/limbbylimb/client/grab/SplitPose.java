package fr.limbbylimb.client.grab;

import net.minecraft.util.Mth;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * How a body being split in half is bent this frame, in its model's pixels (x to its left, y down, z to
 * its back), the same for the model's parts posed by the renderer and the halves the mod draws itself.
 * The cut is the plane x = 0: the half on the body's left ({@code side} +1) and the one on its right (-1).
 *
 * <p>Below the {@link #hinge} the halves are still one body, as drawn. Above it, each half bends away
 * from the other like a ruler held fast at its base and pushed sideways at its tip: the curvature is
 * greatest at the hinge and nothing at the top of the head (a cantilever under a load at its end), so
 * that the turn of the half grows from 0 at the hinge to {@link #tip} at the top, along its length.
 * The bend keeps lengths along the cut (a point at a distance from the cut stays at that distance from
 * the bent cut). Once the hinge has reached the crotch the halves are apart, and each falls to its side,
 * turned about the outer edge of its foot ({@link #fall}).
 *
 * <p>The tear is not clean: its edge zigzags about the middle ({@link #cutX}, the two halves fitting
 * together like torn paper), and strands of flesh still join the halves where they have just come apart,
 * stretching as the gap opens, until each snaps ({@link #strands}). Both drawn from the body's own seed,
 * the same on every client. A pure function of its numbers: no state.
 */
public final class SplitPose {

    /** The top of the head and the crotch: the hinge runs from one to the other. */
    public static final float TOP = -8.0F;
    public static final float CROTCH = 12.0F;
    /** The soles, and how far out from the cut each half's foot is turned about as it falls. */
    private static final float FEET = 24.0F;
    private static final float FALL_PIVOT_X = 4.1F;
    /** Samples of the bent cut, from the hinge to the top. */
    private static final int SAMPLES = 48;
    /** The torn edge: teeth this tall, up to this far either side of the middle, fully torn this far above the hinge (pixels). */
    private static final float TOOTH = 1.0F;
    private static final float JAG = 0.5F;
    private static final float JAG_OPENS = 1.5F;
    /** Strands of flesh across the tear, from the top of the head to the crotch. */
    private static final int STRANDS = 14;

    /**
     * A strand of flesh across the cut, at {@code y} and depth {@code z} (model pixels), {@code width}
     * thick, which snaps once the halves are {@code snapsAt} apart there.
     */
    public record Strand(float y, float z, float width, float snapsAt) {}

    private final float hinge;
    private final float tip;
    private final float fall;
    private final boolean laid;
    private final int seed;
    private final float length;
    /** The bent cut, from the hinge up: how far it has gone out from the middle and up from the hinge, at each sample. */
    private final float[] out = new float[SAMPLES + 1];
    private final float[] up = new float[SAMPLES + 1];

    /**
     * @param hinge where the halves still join (model pixels down from the neck, {@link #TOP} to {@link #CROTCH})
     * @param tip   how far the top of each half has turned away from the other (radians)
     * @param fall  how far each half has fallen to its side, once apart (radians)
     * @param laid  whether the halves have come to rest on the ground
     * @param seed  picks the torn edge and the strands (the body's own)
     */
    SplitPose(float hinge, float tip, float fall, boolean laid, int seed) {
        this.hinge = hinge;
        this.tip = tip;
        this.fall = fall;
        this.laid = laid;
        this.seed = seed;
        this.length = Math.max(0.0F, hinge - TOP);
        float step = length / SAMPLES;
        for (int i = 1; i <= SAMPLES; i++) {
            float a = angleAt((i - 0.5F) * step);
            out[i] = out[i - 1] + Mth.sin(a) * step;
            up[i] = up[i - 1] + Mth.cos(a) * step;
        }
    }

    public float hinge() {
        return hinge;
    }

    /** Whether the halves have come apart (the hinge is at the crotch). */
    public boolean isApart() {
        return hinge >= CROTCH;
    }

    /** Whether the halves lie on the ground, still: what is drawn from then on stays as it is. */
    public boolean isLaid() {
        return laid;
    }

    /**
     * Where the tear runs at height {@code y}, across the middle (model pixels, x): 0 below the hinge,
     * where the body is whole; above it, a tooth of the torn edge, opening up over its first pixels.
     */
    public float cutX(float y) {
        if (y >= hinge) return 0.0F;
        int tooth = Mth.floor((y - TOP) / TOOTH);
        return JAG * noise(seed, tooth) * Math.min(1.0F, (hinge - y) / JAG_OPENS);
    }

    /** The strands of flesh across this body's tear, always the same ones. */
    public List<Strand> strands() {
        List<Strand> strands = new ArrayList<>(STRANDS);
        for (int i = 0; i < STRANDS; i++) {
            float y = TOP + (CROTCH - TOP) * (i + 0.5F + 0.35F * noise(seed + 1, i)) / STRANDS;
            strands.add(new Strand(y, 1.7F * noise(seed + 2, i), 0.35F + 0.15F * (noise(seed + 3, i) + 1.0F),
                    1.2F + 1.0F * (noise(seed + 4, i) + 1.0F)));
        }
        return strands;
    }

    /** Whether the tear has come down to {@code strand}: it joins the halves from then on. */
    public boolean reaches(Strand strand) {
        return strand.y() < hinge;
    }

    /** A number between -1 and 1 for {@code seed} and {@code i}, always the same. */
    private static float noise(int seed, int i) {
        int h = seed * 0x27D4EB2D + i * 0x165667B1;
        h ^= h >>> 15;
        h *= 0x85EBCA6B;
        h ^= h >>> 13;
        return (h & 0xFFFF) / 32767.5F - 1.0F;
    }

    /** The turn of the bent cut {@code d} pixels above the hinge (radians, 0 at the hinge). */
    private float angleAt(float d) {
        if (length <= 0.0F || d <= 0.0F) return 0.0F;
        float u = Math.min(1.0F, d / length);
        return tip * (2.0F * u - u * u);
    }

    /** How much the half of {@code side} is turned at height {@code y}, about the model's z (radians, a {@code ModelPart}'s zRot). */
    public float turn(float side, float y) {
        return side * (angleAt(hinge - y) + fall);
    }

    /** Where the point {@code (x, y, z)} of the half of {@code side} is drawn (model pixels), into {@code dest}. */
    public Vector3f place(float side, float x, float y, float z, Vector3f dest) {
        float px = x;
        float py = y;
        float d = hinge - y;
        if (d > 0.0F && length > 0.0F) {
            float along = side * x;
            float a;
            float cutOut;
            float cutUp;
            if (d >= length) {
                a = tip;
                cutOut = out[SAMPLES] + Mth.sin(a) * (d - length);
                cutUp = up[SAMPLES] + Mth.cos(a) * (d - length);
            } else {
                float i = d / length * SAMPLES;
                int below = Math.min(SAMPLES - 1, (int) i);
                float t = i - below;
                a = angleAt(d);
                cutOut = Mth.lerp(t, out[below], out[below + 1]);
                cutUp = Mth.lerp(t, up[below], up[below + 1]);
            }
            px = side * (cutOut + along * Mth.cos(a));
            py = hinge - cutUp + along * Mth.sin(a);
        }
        if (fall != 0.0F) {
            float pivotX = side * FALL_PIVOT_X;
            float a = side * fall;
            float rx = px - pivotX;
            float ry = py - FEET;
            px = pivotX + rx * Mth.cos(a) - ry * Mth.sin(a);
            py = FEET + rx * Mth.sin(a) + ry * Mth.cos(a);
        }
        return dest.set(px, py, z);
    }

    /** {@code (x, y)} turned by {@code angle} about the model's z, as a {@code ModelPart}'s zRot turns it, into {@code dest}. */
    public static Vector3f turned(float angle, float x, float y, float z, Vector3f dest) {
        float cos = Mth.cos(angle);
        float sin = Mth.sin(angle);
        return dest.set(x * cos - y * sin, x * sin + y * cos, z);
    }
}
