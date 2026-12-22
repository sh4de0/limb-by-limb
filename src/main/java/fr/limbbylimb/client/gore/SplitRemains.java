package fr.limbbylimb.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.limbbylimb.client.ClientConfig;
import fr.limbbylimb.client.grab.HeldFrame;
import fr.limbbylimb.client.render.DrawTarget;
import fr.limbbylimb.client.render.Poses;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * The two halves of a body split in half, lying on the ground (client only): kept, whole, from the frame
 * they come to rest ({@link SplitRenderer}), each on its own, drawn as it was then in the world, after the
 * entities ({@code ClientEvents}), and sunk into the ground at the end. Each half lies on what is under it:
 * once nothing is (the blocks broken), it falls, as an item would, onto whatever is below. The body itself
 * is not drawn any more ({@link #hides}, {@code mixin.client.HiddenBodyMixin}): it dies a moment later, and
 * its corpse would show whole. A client that did not see the split does not have them.
 */
public final class SplitRemains {

    /** What a half wears: armour, clothes. */
    private record Worn(SplitMesh mesh, RenderType type, int color) {}

    /** A half lying, or falling: how far it has dropped from where it came to rest (blocks), and how fast. */
    private static final class Half {
        final Entity body;
        final SplitMesh mesh;
        final List<Worn> worn = new ArrayList<>();
        final ResourceLocation texture;
        final HeldFrame frame;
        final long born;
        /** Lifts the half off the ground it lies on, once settled (model pixels, y down): its lowest point just above it. */
        final float lift;
        /** What it lies on, across the ground, from its lowest point up (world), before any drop. */
        final AABB footprint;
        double drop;
        double dropO;
        double speed;
        boolean resting = true;

        Half(Entity body, SplitMesh mesh, ResourceLocation texture, HeldFrame frame, long born) {
            this.body = body;
            this.mesh = mesh;
            this.texture = texture;
            this.frame = frame;
            this.born = born;
            float lowest = mesh.lowest();
            this.lift = SOLES - GROUND_GAP - lowest;
            float[] e = mesh.extent();
            double minX = Double.MAX_VALUE;
            double maxX = -Double.MAX_VALUE;
            double minZ = Double.MAX_VALUE;
            double maxZ = -Double.MAX_VALUE;
            for (float x : new float[] {e[0], e[1]}) {
                for (float z : new float[] {e[2], e[3]}) {
                    Vec3 corner = frame.toWorld(new Vector3f(x, lowest, z));
                    minX = Math.min(minX, corner.x);
                    maxX = Math.max(maxX, corner.x);
                    minZ = Math.min(minZ, corner.z);
                    maxZ = Math.max(maxZ, corner.z);
                }
            }
            double bottom = frame.toWorld(new Vector3f(0.0F, lowest + lift, 0.0F)).y;
            double inset = Math.min(FOOTPRINT_INSET, Math.min(maxX - minX, maxZ - minZ) / 4.0);
            this.footprint = new AABB(minX + inset, bottom, minZ + inset, maxX - inset, bottom + FOOTPRINT_HEIGHT, maxZ - inset);
        }

        /** Whether something holds it up, {@code drop} blocks down from where it came to rest. */
        boolean supported(ClientLevel level, double drop) {
            return !level.noCollision(footprint.move(0.0, drop - SUPPORT_DEPTH, 0.0));
        }
    }

    /** The soles in model pixels (y down from the neck): where the ground is under a standing body. */
    private static final float SOLES = 24.0F;
    /** The halves' lowest point sits this far above the ground (model pixels): not in the plane of the ground's top. */
    private static final float GROUND_GAP = 0.3F;
    /** What is under a half: its extent across the ground, a little inside its edges, this thick (blocks). */
    private static final double FOOTPRINT_INSET = 0.08;
    private static final double FOOTPRINT_HEIGHT = 0.2;
    /** It is held up by what is within this of its lowest point (blocks). */
    private static final double SUPPORT_DEPTH = 0.06;
    /** Falling, as an item falls (blocks per tick, and the share of its speed kept each tick), found to land within this. */
    private static final double GRAVITY = 0.04;
    private static final double DRAG = 0.98;
    private static final double LANDING_STEP = 0.02;
    /** A fall this fast lands with a thud (blocks per tick). */
    private static final double THUD_SPEED = 0.2;
    /** Fallen this far, out of the world: gone. */
    private static final double LOST_BELOW = 128.0;

    private static final List<Half> HALVES = new ArrayList<>();
    /** The bodies not drawn: the entity itself, not its id (a player respawned is a new entity with the same id). */
    private static final Set<Entity> HIDDEN = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final RandomSource RANDOM = RandomSource.create();
    private static long ticks;

    private SplitRemains() {}

    /** Whether {@code entity}, split in half and lying in halves, is not to be drawn any more. */
    public static boolean hides(Entity entity) {
        return !HIDDEN.isEmpty() && HIDDEN.contains(entity);
    }

    /** {@code body}'s halves have come to rest as {@code left} and {@code right} (its model's pixels), placed by {@code frame}. */
    static void keep(Entity body, SplitMesh left, SplitMesh right, ResourceLocation texture, HeldFrame frame) {
        HIDDEN.add(body);
        HALVES.add(new Half(body, left, texture, frame, ticks));
        HALVES.add(new Half(body, right, texture, frame, ticks));
    }

    /** What {@code body}, just kept, wears over it, cut in halves as it is: kept with them. */
    static void keepLayer(Entity body, SplitMesh left, SplitMesh right, RenderType type, int color) {
        SplitMesh next = left;
        for (Half half : HALVES) {
            if (half.body != body) continue;
            half.worn.add(new Worn(next, type, color));
            next = right;
        }
    }

    /** The end of a client tick: the halves fall if nothing holds them up, sink and go in the end; a body gone from the world is forgotten. */
    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;
        ticks++;
        for (Iterator<Half> it = HALVES.iterator(); it.hasNext(); ) {
            Half half = it.next();
            if (ticks - half.born > GoreTuning.SPLIT_REMAINS_TICKS || half.drop < -LOST_BELOW) {
                it.remove();
                continue;
            }
            fall(level, half);
            pool(mc, level, half);
        }
        HIDDEN.removeIf(Entity::isRemoved);
    }

    /** Blood running out of the cut, spreading on the ground around it, further and further. */
    private static void pool(Minecraft mc, ClientLevel level, Half half) {
        long age = ticks - half.born;
        if (!half.mesh.gore || half.mesh.relief.isEmpty() || !half.resting || mc.player == null || !ClientConfig.gore()) return;
        if (age > GoreTuning.SPLIT_POOL_TICKS || (age + (half.footprint.minX > half.frame.feet().x ? 3 : 0)) % GoreTuning.SPLIT_POOL_EVERY != 0) return;
        float[] from = half.mesh.relief.get(RANDOM.nextInt(half.mesh.relief.size())).corners()[0];
        double reach = GoreTuning.SPLIT_POOL_REACH * Mth.sqrt((float) age / GoreTuning.SPLIT_POOL_TICKS);
        double angle = RANDOM.nextDouble() * Mth.TWO_PI;
        Vec3 at = half.frame.toWorld(new Vector3f(from[0], SOLES, from[2]))
                .add(Math.cos(angle) * reach, half.drop + 0.2, Math.sin(angle) * reach);
        Blood.pool(level, mc.player, at, Mth.lerp(RANDOM.nextFloat(), GoreTuning.SPLIT_POOL_MIN, GoreTuning.SPLIT_POOL_MAX));
    }

    /** Nothing under it: it falls, down to what it lands on. */
    private static void fall(ClientLevel level, Half half) {
        half.dropO = half.drop;
        if (half.resting) {
            if (half.supported(level, half.drop)) return;
            half.resting = false;
        }
        half.speed = (half.speed - GRAVITY) * DRAG;
        double next = half.drop + half.speed;
        for (double at = half.drop - LANDING_STEP; at > next - LANDING_STEP; at -= LANDING_STEP) {
            double step = Math.max(next, at);
            if (half.supported(level, step)) {
                land(level, half, step);
                return;
            }
        }
        half.drop = next;
    }

    private static void land(ClientLevel level, Half half, double at) {
        boolean thud = half.speed < -THUD_SPEED;
        half.drop = at;
        half.speed = 0.0;
        half.resting = true;
        if (thud) {
            Vec3 where = half.footprint.getCenter().add(0.0, at, 0.0);
            level.playLocalSound(where.x, where.y, where.z, SoundEvents.MUD_FALL, SoundSource.PLAYERS, 0.8F, 0.6F, false);
        }
    }

    /** Draws into {@code target}, {@code view} placing world - {@code camera} coordinates, at {@code partialTick}. */
    public static void draw(DrawTarget target, PoseStack view, Vec3 camera, float partialTick) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || HALVES.isEmpty()) return;
        for (Half half : HALVES) {
            HeldFrame frame = half.frame;
            float age = ticks - half.born + partialTick;
            float sink = Math.max(0.0F, age - (GoreTuning.SPLIT_REMAINS_TICKS - GoreTuning.SPLIT_SINK_TICKS)) / GoreTuning.SPLIT_SINK_TICKS;
            float settled = Mth.clamp(age / GoreTuning.SPLIT_SETTLE_TICKS, 0.0F, 1.0F);
            double drop = Mth.lerp(partialTick, half.dropO, half.drop);
            Vec3 feet = frame.feet().add(0.0, drop, 0.0);
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(half.footprint.getCenter().add(0.0, drop, 0.0)));
            view.pushPose();
            Vec3 at = feet.subtract(camera);
            view.translate(at.x, at.y - sink * GoreTuning.SPLIT_SINK_DEPTH * frame.scale(), at.z);
            // As the living entity renderer places a model: turned by the body's yaw, flipped, at the player's scale.
            Poses.rotateDegrees(view, Axis.YP, 180.0F - frame.bodyYaw());
            float scale = 0.9375F * frame.scale();
            view.scale(-scale, -scale, scale);
            view.translate(0.0F, -1.501F + half.lift * settled / 16.0F, 0.0F);
            SplitRenderer.draw(half.mesh, half.texture, light, OverlayTexture.NO_OVERLAY, view, target);
            for (Worn worn : half.worn) {
                target.draw(view, worn.type(), (pose, buffer) ->
                        GoreQuads.emit(worn.mesh().skin, pose, buffer, light, OverlayTexture.NO_OVERLAY, worn.color()));
            }
            view.popPose();
        }
    }

    /** For the automatic test: how many halves of split bodies lie on the ground. */
    public static int count() {
        return HALVES.size();
    }

    /** For the automatic test: how far the half that fell the most has dropped from where it came to rest (blocks, down: negative). */
    public static double lowestDrop() {
        double lowest = 0.0;
        for (Half half : HALVES) lowest = Math.min(lowest, half.drop);
        return lowest;
    }

    /** Leaving the world. */
    public static void clear() {
        HALVES.clear();
        HIDDEN.clear();
    }
}
