package fr.limbbylimb.client.gore.mc26;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.limbbylimb.client.ClientConfig;
import fr.limbbylimb.client.gore.Decapitations;
import fr.limbbylimb.client.gore.GoreMaterial;
import fr.limbbylimb.client.gore.HeadPlacement;
import fr.limbbylimb.client.gore.SpineMesh;
import fr.limbbylimb.client.gore.TornMesh;
import fr.limbbylimb.limb.Limb;
import fr.limbbylimb.limb.SeveredLimb;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

/**
 * Draws the torn-off heads and their spines (26.x), in their body's texture and shape ({@link BodyLooks}), after the world's entities
 * ({@code ClientEvents.onWorldEntitiesSubmitted}), in world - camera coordinates, from
 * {@link Decapitations#drawn}: each head as its {@link HeadPlacement} puts it, in the grabber's hand or
 * thrown (its {@link SeveredLimb} draws only its shadow), and each vertebra turned as its link of the
 * chain ({@link SpineMesh}). One placement for both, so the spine always hangs from the head as drawn.
 */
public final class HeadRenderer {

    private HeadRenderer() {}

    public static void submit(SubmitNodeCollector collector, PoseStack poseStack) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        Vec3 camera = mc.gameRenderer.mainCamera().position();
        float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        int overlay = OverlayTexture.NO_OVERLAY;
        for (Decapitations.DrawnHead head : Decapitations.drawn(partialTick)) {
            boolean gore = ClientConfig.gore() && head.kind().bleeds();
            BodyLooks.Look look = BodyLooks.of(head.owner());
            Identifier skin = look.texture();
            int seed = head.owner().hashCode();
            HeadPlacement placement = head.placement();
            int light = LightCoordsUtil.getLightCoords(level, BlockPos.containing(placement.center()));
            TornMesh mesh = TornMesh.of(Limb.HEAD, look.shape(), seed, TornMesh.Part.SEVERED, gore);
            poseStack.pushPose();
            Vec3 at = placement.center().subtract(camera);
            poseStack.translate(at.x, at.y, at.z);
            poseStack.rotate(placement.rotation());
            // Model space, as the living entity renderer turns it: x and y flipped, the player's scale.
            float scale = Limb.PIXEL * 16.0F * placement.scale();
            poseStack.scale(-scale, -scale, scale);
            Vector3fc center = mesh.center();
            poseStack.translate(-center.x() / 16.0F, -center.y() / 16.0F, -center.z() / 16.0F);
            GoreQuads.submit(collector, poseStack, RenderTypes.entityTranslucent(skin), mesh.quads(TornMesh.Layer.SKIN), light, overlay);
            GoreQuads.submit(collector, poseStack, RenderTypes.entityTranslucent(skin), mesh.quads(TornMesh.Layer.SLEEVE), light, overlay);
            if (gore) GoreQuads.submit(collector, poseStack, RenderTypes.entityCutout(GoreMaterial.TEXTURE), mesh.quads(TornMesh.Layer.GORE), light, overlay);
            poseStack.popPose();
            RenderType vertebrae = gore ? RenderTypes.entityCutout(GoreMaterial.TEXTURE) : RenderTypes.entityTranslucent(skin);
            Vec3[] nodes = head.nodes();
            for (int i = 0; i < nodes.length - 1; i++) {
                Vec3 middle = nodes[i].add(nodes[i + 1]).scale(0.5);
                poseStack.pushPose();
                Vec3 v = middle.subtract(camera);
                poseStack.translate(v.x, v.y, v.z);
                poseStack.rotate(head.turns()[i]);
                poseStack.scale(scale, scale, scale);
                GoreQuads.submit(collector, poseStack, vertebrae, SpineMesh.of(i, seed, gore, look.shape()),
                        LightCoordsUtil.getLightCoords(level, BlockPos.containing(middle)), overlay);
                poseStack.popPose();
            }
        }
    }
}
