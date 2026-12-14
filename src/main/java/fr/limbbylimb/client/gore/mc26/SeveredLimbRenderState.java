package fr.limbbylimb.client.gore.mc26;

import fr.limbbylimb.limb.Limb;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Quaternionf;

/** What {@link SeveredLimbRenderer} draws a torn-off limb from (26.x), taken once per frame. */
public final class SeveredLimbRenderState extends EntityRenderState {

    public Limb limb = Limb.RIGHT_ARM;
    /** Its owner's skin, and their arms' width. */
    public Identifier skin;
    public boolean slim;
    /** The owner's variant ({@code LimbPose.variantSeed}): the torn end matches the stump's family. */
    public int seed;
    public boolean gore;
    public final Quaternionf orientation = new Quaternionf();
    public float sink;
    /** How far it is drawn above where it lies (blocks), its own among the limbs lying with it. */
    public float lift;
}
