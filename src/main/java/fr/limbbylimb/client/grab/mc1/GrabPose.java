package fr.limbbylimb.client.grab.mc1;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.limbbylimb.client.grab.GrabClient;
import fr.limbbylimb.client.grab.GrabScene;
import fr.limbbylimb.client.grab.HeldFrame;
import fr.limbbylimb.client.render.Poses;
import fr.limbbylimb.client.render.mc1.EntityFrame;
import fr.limbbylimb.limb.Limb;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.function.Function;

/**
 * A grab as one frame draws it (1.x), carried by the entity's {@link EntityFrame}: taken when the game
 * starts drawing it from {@link GrabClient} ({@link #extract}, before {@code LimbPose}, which takes the
 * grabber's hands from here), then applied where the model is placed ({@link #tilt}) and posed
 * ({@link #poseHeld}). The grabber's body faces where they look; the one held (a player, or a mob) is
 * moved to where they hang, facing the grabber, tilted and posed. Twin of {@code mc26.GrabPose}.
 */
public final class GrabPose {

    @Nullable
    private GrabScene asGrabber;
    @Nullable
    private GrabScene asHeld;

    public static GrabPose of(EntityFrame frame) {
        return frame.grab();
    }

    /** The game starts drawing {@code entity} (a player, or a mob that can lose its limbs): takes the grab it is in, and places it. */
    public static void extract(LivingEntity entity, EntityFrame frame) {
        GrabPose pose = of(frame);
        pose.asGrabber = null;
        pose.asHeld = null;
        // Only a grab mounts a body on a player: never drawn sitting.
        if (entity.getVehicle() instanceof Player) frame.notSitting = true;
        float partialTick = frame.partialTick();
        GrabScene grabbing = entity instanceof Player player ? GrabClient.asGrabber(player, partialTick) : null;
        GrabScene held = GrabClient.asHeld(entity, partialTick);
        if (grabbing == null && held == null) return;
        float headYaw = frame.bodyRot + frame.netHeadYaw;

        if (grabbing != null) {
            pose.asGrabber = grabbing;
            // The body turns to face what the hands hold (and back, as they let go).
            float hands = Math.max(grabbing.handWeight(Limb.RIGHT_ARM), grabbing.handWeight(Limb.LEFT_ARM));
            frame.bodyRot = Mth.rotLerp(hands, frame.bodyRot, GrabScene.viewYaw((Player) entity, partialTick));
        }

        if (held != null) {
            pose.asHeld = held;
            if (held.holdsBody()) {
                HeldFrame heldFrame = held.heldFrame();
                frame.x = heldFrame.feet().x;
                frame.y = heldFrame.feet().y;
                frame.z = heldFrame.feet().z;
                frame.bodyRot = heldFrame.bodyYaw();
                // Hanging, not sitting.
                frame.notSitting = true;
            }
        }
        frame.netHeadYaw = Mth.clamp(Mth.wrapDegrees(headYaw - frame.bodyRot), -75.0F, 75.0F);
        frame.turned = true;
    }

    /** Where {@code arm} of this grabber's hand goes this frame (world), if the grab moves it. */
    @Nullable
    public Vec3 handTarget(Limb arm) {
        return asGrabber == null || asGrabber.handWeight(arm) <= 0 ? null : asGrabber.handTarget(arm);
    }

    /** How long this grabber's arms are drawn (multiplier of each segment). */
    public float armScale() {
        return asGrabber == null ? 1.0F : asGrabber.armScale();
    }

    public float handWeight(Limb arm) {
        return asGrabber == null ? 0.0F : asGrabber.handWeight(arm);
    }

    /**
     * After vanilla turned the model by its body's yaw ({@code LivingEntityRenderer.setupRotations}), after
     * the tear's jolt: the held player's swing and lean, about the grip, as {@link HeldFrame#tilt} has it.
     */
    public static void tilt(EntityFrame frame, PoseStack poseStack) {
        GrabScene held = of(frame).asHeld;
        if (held == null || !held.holdsBody()) return;
        HeldFrame heldFrame = held.heldFrame();
        float pivot = heldFrame.tiltPivot();
        poseStack.translate(0.0F, pivot, 0.0F);
        Poses.rotateDegrees(poseStack, Axis.ZP, heldFrame.tiltRollPitch()[0]);
        Poses.rotateDegrees(poseStack, Axis.XP, heldFrame.tiltRollPitch()[1]);
        poseStack.translate(0.0F, -pivot, 0.0F);
    }

    /**
     * At the end of vanilla's {@code PlayerModel.setupAnim}, before the limbs' own pose: the held player's limbs
     * dangle, thrash, and the torn one is pulled and stretched (blended with vanilla's as they are let go);
     * a head being torn off is pulled up off the neck. The outer layers follow afterwards ({@code pose.mc1.BentLimbs}).
     */
    public static void poseHeld(PlayerModel<?> model, EntityFrame frame) {
        poseHeld(limb -> part(model, limb), frame);
    }

    /** The same for a body whose parts are {@code parts} (a mob's, once vanilla posed it). */
    public static void poseHeld(Function<Limb, ModelPart> parts, EntityFrame frame) {
        GrabScene held = of(frame).asHeld;
        if (held == null || held.heldWeight() <= 0) return;
        float weight = held.heldWeight();
        for (Limb limb : Limb.LIMBS) {
            Vector3fc rotation = held.rotation(limb);
            if (rotation == null) continue;
            ModelPart part = parts.apply(limb);
            part.xRot = Mth.lerp(weight, part.xRot, rotation.x());
            part.yRot = Mth.lerp(weight, part.yRot, rotation.y());
            part.zRot = Mth.lerp(weight, part.zRot, rotation.z());
            part.yScale = Mth.lerp(weight, part.yScale, held.stretch(limb));
        }
        Vector3fc pulled = held.headOffset();
        if (pulled != null) {
            // The head pulled up off the neck, turned as the hand holds it.
            float w = held.headWeight() * weight;
            ModelPart head = parts.apply(Limb.HEAD);
            Quaternionf own = new Quaternionf().rotationZYX(head.zRot, head.yRot, head.xRot);
            Vector3f angles = own.slerp(held.headTurn(), w).getEulerAnglesZYX(new Vector3f());
            head.setRotation(angles.x, angles.y, angles.z);
            head.setPos(head.x + pulled.x() * w, head.y + pulled.y() * w, head.z + pulled.z() * w);
        }
    }

    /** How far the held player's head is pulled up off the neck, still on, as drawn (model pixels); null when it is not pulled up. */
    @Nullable
    public static Vector3f headPull(EntityFrame frame) {
        GrabScene held = of(frame).asHeld;
        Vector3fc pulled = held == null ? null : held.headOffset();
        if (pulled == null || pulled.y() >= 0) return null;
        return new Vector3f(pulled).mul(held.headWeight() * held.heldWeight());
    }

    private static ModelPart part(PlayerModel<?> model, Limb limb) {
        return switch (limb) {
            case RIGHT_ARM -> model.rightArm;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_LEG -> model.rightLeg;
            case LEFT_LEG -> model.leftLeg;
            case HEAD -> model.head;
        };
    }
}
