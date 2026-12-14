package fr.limbbylimb.client.gore.mc26;

import fr.limbbylimb.client.gore.BodyShape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What the parts torn off a body are drawn with (26.x): its texture and its {@link BodyShape}. A mob's
 * as it was last drawn ({@link #record}, every frame it is: a severed limb or head outlives the sight of
 * its body, and a zombie villager's or a drowned's texture is its own); anyone else's, a player's skin
 * (the default skin for their UUID if this client does not know them).
 */
public final class BodyLooks {

    public record Look(Identifier texture, BodyShape shape) {}

    private static final int MAX_KEPT = 512;
    private static final Map<UUID, Look> MOBS = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Look> eldest) {
            return size() > MAX_KEPT;
        }
    };

    private BodyLooks() {}

    /** {@code owner}, a mob, is drawn with {@code texture} and {@code shape} this frame. */
    public static void record(UUID owner, Identifier texture, BodyShape shape) {
        Look look = MOBS.get(owner);
        if (look == null || !look.texture().equals(texture) || look.shape() != shape) MOBS.put(owner, new Look(texture, shape));
    }

    public static Look of(UUID owner) {
        Look mob = MOBS.get(owner);
        if (mob != null) return mob;
        PlayerSkin skin = skinOf(owner);
        return new Look(skin.body().texturePath(), BodyShape.player(skin.model() == PlayerModelType.SLIM));
    }

    /** {@code owner}'s skin, or the default one for their UUID if this client does not know them. */
    private static PlayerSkin skinOf(UUID owner) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        PlayerInfo info = connection == null ? null : connection.getPlayerInfo(owner);
        return info != null ? info.getSkin() : DefaultPlayerSkin.get(owner);
    }

    /** Leaving the world. */
    public static void clear() {
        MOBS.clear();
    }
}
