package fr.limbbylimb.client.grab;

import fr.limbbylimb.grab.GrabTuning;
import net.minecraft.util.Mth;

/**
 * How far a split's tear has run down the body, {@code ticks} after it began, and how hard it is being
 * pulled: not a steady cut, but what a body gives way to. The skull holds while the hands strain, then
 * cracks open in two goes; the neck tears quickly; the ribs hold and give one after the other; the belly
 * rips along; the pelvis holds longest, then gives, and the halves are apart. Holding, the strain builds
 * (the halves bend further and shake, {@link GrabScene}); giving, the tear jumps and the strain is let go
 * at once (the halves spring back). A pure function of time, the same on every client; read by the scene
 * for the pose and by {@link GrabClient} for the sounds.
 */
public final class SplitTear {

    /** What a stage of the tear does. */
    public enum Kind {
        /** The body holds: the tear creeps, the strain builds. */
        HOLD,
        /** It gives way: the tear jumps, the strain goes. */
        GIVE,
        /** It rips along, wet, without much of a fight. */
        RIP
    }

    /** What the body does as a stage begins, for its sounds: the skull straining then cracking, a rib snapping, the belly ripping. */
    public enum Event { SKULL_STRAIN, CROWN_CRACK, SKULL_HOLD, SKULL_SHATTER, JAW_SNAP, STERNUM_STRAIN, UPPER_RIBS_SNAP, RIBS_HOLD, LOWER_RIBS_CRACK,
        BELLY_RIP, PELVIS_STRAIN, PELVIS_CRACK }

    /** A stage of the tear: how long it lasts (before being fitted to the tear's length), and where it brings the tear (model pixels down from the neck). */
    private record Stage(Kind kind, Event event, float ticks, float to) {}

    private static final Stage[] STAGES = {
            new Stage(Kind.HOLD, Event.SKULL_STRAIN, 7.0F, -7.6F),
            new Stage(Kind.GIVE, Event.CROWN_CRACK, 2.0F, -4.5F),
            new Stage(Kind.HOLD, Event.SKULL_HOLD, 4.0F, -4.0F),
            new Stage(Kind.GIVE, Event.SKULL_SHATTER, 2.0F, -1.0F),
            new Stage(Kind.RIP, Event.JAW_SNAP, 3.0F, 1.0F),
            new Stage(Kind.HOLD, Event.STERNUM_STRAIN, 5.0F, 1.5F),
            new Stage(Kind.GIVE, Event.UPPER_RIBS_SNAP, 1.0F, 3.0F),
            new Stage(Kind.HOLD, Event.RIBS_HOLD, 3.0F, 3.3F),
            new Stage(Kind.GIVE, Event.LOWER_RIBS_CRACK, 1.0F, 5.0F),
            new Stage(Kind.HOLD, Event.RIBS_HOLD, 2.0F, 5.2F),
            new Stage(Kind.GIVE, Event.LOWER_RIBS_CRACK, 1.0F, 7.0F),
            new Stage(Kind.RIP, Event.BELLY_RIP, 4.0F, 10.0F),
            new Stage(Kind.HOLD, Event.PELVIS_STRAIN, 7.0F, 10.4F),
            new Stage(Kind.GIVE, Event.PELVIS_CRACK, 2.0F, SplitPose.CROTCH),
    };
    /** The stages' own lengths are fitted to the server's: the halves are apart at {@link GrabTuning#SPLIT_APART_TICK}. */
    private static final float FIT;

    static {
        float total = 0.0F;
        for (Stage stage : STAGES) total += stage.ticks();
        FIT = GrabTuning.SPLIT_TEAR_TICKS / total;
    }

    /** Where the tear is (model pixels down from the neck), how hard it is pulled (0 to 1), and since when the last give began (ticks; huge if none yet). */
    private final float hinge;
    private final float strain;
    private final float sinceGive;
    private final int stage;

    private SplitTear(float hinge, float strain, float sinceGive, int stage) {
        this.hinge = hinge;
        this.strain = strain;
        this.sinceGive = sinceGive;
        this.stage = stage;
    }

    /** The tear {@code ticks} after it began (before: at the top of the head; after: apart). */
    public static SplitTear at(float ticks) {
        float from = SplitPose.TOP;
        float start = 0.0F;
        float lastGive = -1.0E6F;
        for (int i = 0; i < STAGES.length; i++) {
            Stage s = STAGES[i];
            float length = s.ticks() * FIT;
            if (s.kind() == Kind.GIVE && ticks >= start) lastGive = start;
            if (ticks < start + length || i == STAGES.length - 1) {
                float u = Mth.clamp((ticks - start) / length, 0.0F, 1.0F);
                return switch (s.kind()) {
                    // Barely moving, the hands pulling harder and harder.
                    case HOLD -> new SplitTear(Mth.lerp(u * u, from, s.to()), (float) Math.pow(GrabScene.smooth(u), 1.5), ticks - lastGive, i);
                    // All at once, the strain gone with it.
                    case GIVE -> new SplitTear(Mth.lerp(1.0F - (1.0F - u) * (1.0F - u), from, s.to()), 1.0F - GrabScene.smooth(Math.min(1.0F, 2.0F * u)),
                            ticks - lastGive, i);
                    // Along, in little stutters (always on: never going back).
                    case RIP -> new SplitTear(Mth.lerp(u - 0.08F * Mth.sin(6.0F * Mth.PI * u) / (6.0F * Mth.PI), from, s.to()),
                            0.35F * Mth.sin(Mth.PI * u), ticks - lastGive, i);
                };
            }
            from = s.to();
            start += length;
        }
        return new SplitTear(SplitPose.CROTCH, 0.0F, ticks - lastGive, STAGES.length - 1);
    }

    public float hinge() {
        return hinge;
    }

    public float strain() {
        return strain;
    }

    /** Ticks since the last give began: the halves spring back from it. */
    public float sinceGive() {
        return sinceGive;
    }

    /** Which stage the tear is in (an index, the same for every tear: a change of stage is an event). */
    public int stage() {
        return stage;
    }

    public Kind kind() {
        return STAGES[stage].kind();
    }

    /** What the body does as this stage begins. */
    public Event event() {
        return STAGES[stage].event();
    }
}
