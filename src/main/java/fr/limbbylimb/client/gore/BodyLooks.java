package fr.limbbylimb.client.gore;

import net.minecraft.resources.ResourceLocation;

import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

//? if >=26.1 {
/*import fr.limbbylimb.client.render.mc26.PlayerSkins;
*///?} else {
import fr.limbbylimb.client.render.mc1.PlayerSkins;
//?}

/**
 * What the parts torn off a body are drawn with: its texture and its {@link BodyShape}. A mob's
 * as it was last drawn ({@link #record}, every frame it is: a severed limb or head outlives the sight of
 * its body, and a zombie villager's or a drowned's texture is its own); anyone else's, a player's skin
 * (the default skin for their UUID if this client does not know them).
 */
public final class BodyLooks {

    public record Look(ResourceLocation texture, BodyShape shape) {}

    private static final int MAX_KEPT = 512;
    private static final Map<UUID, Look> MOBS = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Look> eldest) {
            return size() > MAX_KEPT;
        }
    };

    private BodyLooks() {}

    /** {@code owner}, a mob, is drawn with {@code texture} and {@code shape} this frame. */
    public static void record(UUID owner, ResourceLocation texture, BodyShape shape) {
        Look look = MOBS.get(owner);
        if (look == null || !look.texture().equals(texture) || look.shape() != shape) MOBS.put(owner, new Look(texture, shape));
    }

    public static Look of(UUID owner) {
        Look mob = MOBS.get(owner);
        if (mob != null) return mob;
        return new Look(PlayerSkins.texture(owner), BodyShape.player(PlayerSkins.slim(owner)));
    }

    /** The shape of a mob as it was last drawn; null for anyone else. */
    @Nullable
    static BodyShape mobShape(UUID owner) {
        Look mob = MOBS.get(owner);
        return mob == null ? null : mob.shape();
    }

    /** Leaving the world. */
    public static void clear() {
        MOBS.clear();
    }
}
