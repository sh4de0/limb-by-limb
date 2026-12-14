package fr.limbbylimb.client.gore.mc1;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.limbbylimb.client.ClientConfig;
import fr.limbbylimb.client.gore.BodyLooks;
import fr.limbbylimb.client.gore.HeadRenderer;
import fr.limbbylimb.client.gore.SeveredLimbDrawing;
import fr.limbbylimb.client.render.mc1.BufferTarget;
import fr.limbbylimb.limb.SeveredLimb;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Draws a {@link SeveredLimb} (1.x), but a head with a spine ({@link HeadRenderer} does, with it): read
 * from the entity as it is drawn, drawn by {@link SeveredLimbDrawing} at its drawn offset
 * ({@link #getRenderOffset}), with the entity's shadow. Twin of {@code mc26.SeveredLimbRenderer}.
 */
public final class SeveredLimbRenderer extends EntityRenderer<SeveredLimb> {

    public SeveredLimbRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = SeveredLimbDrawing.SHADOW_RADIUS;
    }

    @Override
    public void render(SeveredLimb severed, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        // A head with a spine is drawn with it, from where it came out of the hand (HeadRenderer): here only its shadow.
        if (!severed.limb().isHead() || !severed.bodyKind().isAlive()) {
            BodyLooks.Look look = BodyLooks.of(severed.owner());
            SeveredLimbDrawing.draw(severed.limb(), look.shape(), look.texture(), severed.owner().hashCode(),
                    ClientConfig.gore() && severed.bodyKind().bleeds(), severed.scale(), severed.orientation(partialTick, new Quaternionf()),
                    SeveredLimbDrawing.lift(severed.getId()), severed.sink(partialTick), light, poseStack, new BufferTarget(buffers));
        }
        super.render(severed, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    public Vec3 getRenderOffset(SeveredLimb severed, float partialTick) {
        return severed.drawnOffset(partialTick);
    }

    @Override
    public ResourceLocation getTextureLocation(SeveredLimb severed) {
        return BodyLooks.of(severed.owner()).texture();
    }
}
