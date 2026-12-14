package fr.limbbylimb.client.dev.mc26;

import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The skin the automatic test gives the local player (26.x, read by {@code mixin.client.mc26.body.AbstractClientPlayerMixin}):
 * none outside the test. The test's player has the default skin its name gives, whose arms may be wide
 * or slim: this forces the other kind.
 */
public final class TestSkin {

    @Nullable
    private static PlayerSkin override;

    private TestSkin() {}

    public static PlayerSkin orElse(PlayerSkin skin) {
        return override != null ? override : skin;
    }

    /** Gives the local player a default skin with arms of {@code model}'s kind. */
    public static void force(PlayerModelType model) {
        for (long i = 0; ; i++) {
            PlayerSkin skin = DefaultPlayerSkin.get(new UUID(0L, i));
            if (skin.model() == model) {
                override = skin;
                return;
            }
        }
    }

    public static void clear() {
        override = null;
    }
}
