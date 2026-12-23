package fr.limbbylimb.mixin.client.mc26.mob;

import fr.limbbylimb.client.grab.CreeperFuse;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Client side, every loader (26.x): a creeper's render state also carries how white it flashes in a grabber's hands ({@link CreeperFuse#flash}). */
@Mixin(CreeperRenderState.class)
public abstract class CreeperRenderStateMixin implements CreeperFuse.Flashing {

    @Unique
    private float limbbylimb$flash = Float.NaN;

    @Override
    public float limbbylimb$flash() {
        return limbbylimb$flash;
    }

    @Override
    public void limbbylimb$setFlash(float flash) {
        limbbylimb$flash = flash;
    }
}
