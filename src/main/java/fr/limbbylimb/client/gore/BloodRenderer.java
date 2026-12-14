package fr.limbbylimb.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.limbbylimb.client.ClientConfig;
import fr.limbbylimb.client.render.DrawTarget;
import fr.limbbylimb.client.render.Vertices;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws {@link Blood}, after the world's entities ({@code ClientEvents}), in world - camera coordinates
 * placed by the view's pose (the camera's rotation in 1.20.1, nothing since): the splatters as quads lying on their block faces, fading at the end,
 * and the drops and bits of flesh as small cubes, a falling drop drawn longer the faster it falls.
 * Nothing with gore off.
 */
public final class BloodRenderer {

    /** How far a splatter stands off its face: a little, and a little more far away, against depth fighting. */
    private static final double LIFT = 0.003;
    private static final double LIFT_PER_BLOCK = 0.00015;

    private BloodRenderer() {}

    /** Draws into {@code target}, {@code view} placing world - {@code camera} coordinates, at {@code partialTick}. */
    public static void draw(DrawTarget target, PoseStack view, Vec3 camera, float partialTick) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !ClientConfig.gore()) return;
        target.draw(view, RenderType.entityTranslucent(GoreMaterial.SPLATTER_TEXTURE),
                (pose, buffer) -> splatters(pose, buffer, level, camera, partialTick));
        target.draw(view, RenderType.entityCutoutNoCull(GoreMaterial.TEXTURE),
                (pose, buffer) -> drops(pose, buffer, level, camera, partialTick));
    }

    private static void splatters(PoseStack.Pose pose, VertexConsumer buffer, ClientLevel level, Vec3 camera, float partialTick) {
        int index = 0;
        for (Blood.Splatter splatter : Blood.splatters()) {
            index++;
            double distance = splatter.center().distanceTo(camera);
            if (distance > GoreTuning.DRAW_DISTANCE) continue;
            float alpha = splatter.alpha(partialTick);
            if (alpha <= 0) continue;
            Direction face = splatter.face();
            Vector3f normal = face.step();
            // Two directions along the face, turned by the splatter's angle.
            Vector3f across = face.getAxis() == Direction.Axis.Y ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0).cross(normal);
            Vector3f along = new Vector3f(normal).cross(across);
            float cos = Mth.cos(splatter.angle());
            float sin = Mth.sin(splatter.angle());
            Vector3f a = new Vector3f(across).mul(cos).add(new Vector3f(along).mul(sin)).mul(splatter.size() / 2);
            Vector3f b = new Vector3f(along).mul(cos).sub(new Vector3f(across).mul(sin)).mul(splatter.size() / 2);
            double lift = LIFT + LIFT_PER_BLOCK * distance + (index % 8) * 0.0004;
            Vec3 center = splatter.center().add(normal.x * lift, normal.y * lift, normal.z * lift).subtract(camera);
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(splatter.center().add(normal.x * 0.5, normal.y * 0.5, normal.z * 0.5)));
            int color = Math.round(alpha * 255) << 24 | 0xFFFFFF;
            int[] tile = GoreMaterial.splatter(splatter.variant());
            float u0 = tile[0] / 64.0F;
            float u1 = (tile[0] + tile[2]) / 64.0F;
            float v0 = tile[1] / 32.0F;
            float v1 = (tile[1] + tile[2]) / 32.0F;
            vertex(pose, buffer, center, -a.x - b.x, -a.y - b.y, -a.z - b.z, color, u0, v0, light, normal);
            vertex(pose, buffer, center, -a.x + b.x, -a.y + b.y, -a.z + b.z, color, u0, v1, light, normal);
            vertex(pose, buffer, center, a.x + b.x, a.y + b.y, a.z + b.z, color, u1, v1, light, normal);
            vertex(pose, buffer, center, a.x - b.x, a.y - b.y, a.z - b.z, color, u1, v0, light, normal);
        }
    }

    private static void drops(PoseStack.Pose pose, VertexConsumer buffer, ClientLevel level, Vec3 camera, float partialTick) {
        for (Blood.Drop drop : Blood.drops()) {
            double x = Mth.lerp(partialTick, drop.xo, drop.x);
            double y = Mth.lerp(partialTick, drop.yo, drop.y);
            double z = Mth.lerp(partialTick, drop.zo, drop.z);
            Vec3 at = new Vec3(x, y, z);
            if (at.distanceTo(camera) > GoreTuning.DRAW_DISTANCE) continue;
            // A bit fades by shrinking (cutout has no transparency); a falling drop stretches along its fall.
            float half = drop.size / 2 * (drop.bit ? drop.alpha(partialTick) : 1.0F);
            if (half <= 0) continue;
            float tall = drop.bit ? half : half * (1.0F + Math.min(1.0F, (float) drop.speed() * 4.0F));
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(at));
            GoreMaterial material = drop.bit ? (System.identityHashCode(drop) % 3 == 0 ? GoreMaterial.CLOT : GoreMaterial.FLESH) : GoreMaterial.BLOOD;
            int pick = System.identityHashCode(drop);
            float u = (material.u() + Math.floorMod(pick, material.width() - 2)) / GoreMaterial.TEXTURE_SIZE;
            float v = (material.v() + Math.floorMod(pick >> 8, material.height() - 2)) / GoreMaterial.TEXTURE_SIZE;
            float texel = 2.0F / GoreMaterial.TEXTURE_SIZE;
            cube(pose, buffer, at.subtract(camera), half, tall, u, v, texel, light);
        }
    }

    /** A box {@code half} wide and {@code tall} high either side of its centre, every face showing the same patch of texture. */
    private static void cube(PoseStack.Pose pose, VertexConsumer buffer, Vec3 center, float half, float tall, float u, float v, float texel,
                             int light) {
        Vector3f extent = new Vector3f(half, tall, half);
        for (Direction face : Direction.values()) {
            Vector3f normal = face.step();
            // The face's centre, and its two half-sides: along the other two axes.
            Vec3 middle = center.add(normal.x * extent.x, normal.y * extent.y, normal.z * extent.z);
            Vector3f a = face.getAxis() == Direction.Axis.X ? new Vector3f(0, tall, 0) : new Vector3f(half, 0, 0);
            Vector3f b = face.getAxis() == Direction.Axis.Z ? new Vector3f(0, tall, 0) : new Vector3f(0, 0, half);
            vertex(pose, buffer, middle, -a.x - b.x, -a.y - b.y, -a.z - b.z, -1, u, v, light, normal);
            vertex(pose, buffer, middle, -a.x + b.x, -a.y + b.y, -a.z + b.z, -1, u, v + texel, light, normal);
            vertex(pose, buffer, middle, a.x + b.x, a.y + b.y, a.z + b.z, -1, u + texel, v + texel, light, normal);
            vertex(pose, buffer, middle, a.x - b.x, a.y - b.y, a.z - b.z, -1, u + texel, v, light, normal);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 center, float dx, float dy, float dz, int color, float u,
                               float v, int light, Vector3f normal) {
        Matrix4f matrix = pose.pose();
        Vector3f position = matrix.transformPosition((float) (center.x + dx), (float) (center.y + dy), (float) (center.z + dz), new Vector3f());
        Vector3f n = Vertices.normal(pose, normal, new Vector3f());
        Vertices.put(buffer, position.x, position.y, position.z, color, u, v, OverlayTexture.NO_OVERLAY, light, n.x, n.y, n.z);
    }
}
