package fr.limbbylimb.client.corpse;

import fr.limbbylimb.client.gore.ModelShapes;
import fr.limbbylimb.client.render.Poses;
import fr.limbbylimb.limb.Limb;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Where a body's model is and how each of its parts is turned, for one frame: its place in the world, its
 * whole turn, and the turn of each {@link Limb} (the head too) and of the torso. Either taken from what the
 * game has just drawn ({@link #takeRoot}, {@link #takeParts}) or given to it ({@link #applyRoot},
 * {@link #applyParts}): a {@link Corpse} is drawn from nothing else.
 */
public final class BodyPose {

    /** The torso, after the parts of {@link Limb}. */
    static final int TORSO = Limb.values().length;
    private static final int PARTS = TORSO + 1;

    /** Where the game places the entity's model (world): what its shadow, light and culling go by. */
    Vec3 place = Vec3.ZERO;
    /** From there to between the feet (blocks, before the entity's own scale), and the body's turn (at rest: up is +y, its back +z, its right +x). */
    final Vector3f feet = new Vector3f();
    final Quaternionf turn = new Quaternionf();
    /** Each part's turn: xRot, yRot, zRot. */
    final float[][] turns = new float[PARTS][3];
    /** Each part's place (model pixels), as taken; and how far from it to the model's own rest place it is (0 to 1). */
    final float[][] pivots = new float[PARTS][3];
    float settled;
    /** How far each part is moved from there along the body's depth, towards its back (model pixels). */
    final float[] depths = new float[PARTS];
    /** How far each elbow and knee is bent (radians, by {@link Limb#LIMBS}): 0 straight, positive the way it goes, an elbow forwards, a knee backwards. */
    final float[] bend = new float[Limb.LIMBS.size()];
    /**
     * The upper torso's turn from the pelvis, in the torso's own space: folded at the waist. The pelvis is
     * where {@link #turn} has the body, its legs with it; the arms and the neck, turned and placed above as
     * if the waist were straight, go with the upper torso.
     */
    final Quaternionf waist = new Quaternionf();
    /** When it was taken (the corpses' clock). */
    float time;

    /** A body standing at {@code place}, facing {@code bodyYaw}, its limbs straight. */
    static BodyPose standing(Vec3 place, float bodyYaw) {
        BodyPose pose = new BodyPose();
        pose.place = place;
        pose.turn.rotationY((float) Math.toRadians(180.0F - bodyYaw));
        pose.settled = 1.0F;
        return pose;
    }

    // --- For the automatic test, which lays bodies in poses of its own ({@link DrawnBody#setTestPose}) ---

    /** Stands at {@code at} (world), facing {@code bodyYaw}, leaning {@code back} (radians, lying on its back at a quarter turn). */
    public void stand(Vec3 at, float bodyYaw, float back) {
        place = at;
        feet.zero();
        turn.rotationY((float) Math.toRadians(180.0F - bodyYaw)).rotateX(back);
    }

    public void turn(Limb limb, float xRot, float yRot, float zRot) {
        turns[limb.ordinal()][0] = xRot;
        turns[limb.ordinal()][1] = yRot;
        turns[limb.ordinal()][2] = zRot;
    }

    public void bend(Limb limb, float angle) {
        bend[limb.ordinal()] = angle;
    }

    public void fold(Quaternionfc upperTorso) {
        waist.set(upperTorso);
    }

    BodyPose copy() {
        BodyPose copy = new BodyPose();
        copy.place = place;
        copy.feet.set(feet);
        copy.turn.set(turn);
        for (int i = 0; i < PARTS; i++) {
            copy.turns[i] = turns[i].clone();
            copy.pivots[i] = pivots[i].clone();
        }
        System.arraycopy(depths, 0, copy.depths, 0, PARTS);
        System.arraycopy(bend, 0, copy.bend, 0, bend.length);
        copy.waist.set(waist);
        copy.settled = settled;
        copy.time = time;
        return copy;
    }

    /** The renderer has just turned the model: {@code before} it did, and {@code after}. */
    void takeRoot(Matrix4f before, Matrix4f after) {
        Matrix4f own = before.invert(new Matrix4f()).mul(after);
        own.getTranslation(feet);
        own.getUnnormalizedRotation(turn);
    }

    void applyRoot(PoseStack poseStack) {
        poseStack.translate(feet.x, feet.y, feet.z);
        Poses.rotate(poseStack, turn);
    }

    /** The model has just been posed. */
    void takeParts(Function<Limb, ModelPart> parts, ModelPart torso) {
        for (int i = 0; i < PARTS; i++) {
            ModelPart part = i == TORSO ? torso : parts.apply(Limb.values()[i]);
            turns[i][0] = part.xRot;
            turns[i][1] = part.yRot;
            turns[i][2] = part.zRot;
            pivots[i][0] = part.x;
            pivots[i][1] = part.y;
            pivots[i][2] = part.z;
        }
        settled = 0.0F;
    }

    /** Poses a model's parts, each handed to {@code remember} before it is changed (1.x models are shared, and not reset). */
    void applyParts(Function<Limb, ModelPart> parts, ModelPart torso, Consumer<ModelPart> remember) {
        for (int i = 0; i < PARTS; i++) {
            ModelPart part = i == TORSO ? torso : parts.apply(Limb.values()[i]);
            remember.accept(part);
            part.setRotation(turns[i][0], turns[i][1], turns[i][2]);
            Vector3f rest = ModelShapes.pivot(part);
            part.setPos(Mth.lerp(settled, pivots[i][0], rest.x), Mth.lerp(settled, pivots[i][1], rest.y), 
                    Mth.lerp(settled, pivots[i][2], rest.z) + depths[i]);
        }
    }
}
