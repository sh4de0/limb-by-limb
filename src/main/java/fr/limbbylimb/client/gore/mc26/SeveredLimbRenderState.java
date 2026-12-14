package fr.limbbylimb.client.gore.mc26;

import fr.limbbylimb.client.gore.BodyShape;
import fr.limbbylimb.limb.Limb;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Quaternionf;

/** What {@link SeveredLimbRenderer} draws a torn-off limb from (26.x), taken once per frame. */
public final class SeveredLimbRenderState extends EntityRenderState {

    public Limb limb = Limb.RIGHT_ARM;
    /** Its body's texture and boxes ({@code BodyLooks}). */
    public Identifier texture;
    public BodyShape shape;
    /** The owner's variant ({@code LimbPose.variantSeed}): the torn end matches the stump's family. */
    public int seed;
    /** Whether it is drawn with gore: the setting on, and a body of flesh. */
    public boolean gore;
    /** Whether a head is drawn here, not with a spine by {@code HeadRenderer} (a body without one). */
    public boolean headHere;
    /** Its body's size ({@code SeveredLimb.scale}). */
    public float scale = 1.0F;
    public final Quaternionf orientation = new Quaternionf();
    public float sink;
    /** How far it is drawn above where it lies (blocks), its own among the limbs lying with it. */
    public float lift;
}
