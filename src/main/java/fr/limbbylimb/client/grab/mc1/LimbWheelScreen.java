package fr.limbbylimb.client.grab.mc1;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import fr.limbbylimb.client.grab.LimbWheel;
import fr.limbbylimb.limb.Limb;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * The limb wheel on screen (1.20.1 to 1.21.x; twin of {@code mc26.LimbWheelScreen}): opened while
 * holding the use button with someone held, it frees the cursor over the game, which keeps running
 * behind it. Letting the button go over a sector, or clicking one, tears that limb off; in the middle, or
 * with Escape, nothing (a quick click leaves it open, to choose with a click). Layout and choice: {@link LimbWheel}.
 */
public final class LimbWheelScreen extends Screen {

    private final LimbWheel wheel;

    public LimbWheelScreen(LivingEntity held) {
        super(Component.translatable("gui.limbbylimb.wheel.title"));
        this.wheel = new LimbWheel(held);
    }

    /** For the automatic test. */
    public LimbWheel wheel() {
        return wheel;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (minecraft.player == null || wheel.isStale(minecraft.player)) onClose();
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // The game stays in view: no blur, no darkening.
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int cx = width / 2;
        int cy = height / 2;
        Limb hovered = hoveredAt(mouseX, mouseY);
        int r = LimbWheel.RADIUS;
        for (int i = 0; i < wheel.sectorCount(); i++) {
            Limb limb = wheel.sector(i);
            int color = !wheel.isAvailable(limb) ? LimbWheel.COLOR_MISSING : limb == hovered ? LimbWheel.COLOR_HOVERED : LimbWheel.COLOR_IDLE;
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, (color >>> 24) / 255.0F);
            graphics.blit(LimbWheel.texture(i), cx - r, cy - r, 2 * r, 2 * r, 0.0F, 0.0F, LimbWheel.TEXTURE_SIZE, LimbWheel.TEXTURE_SIZE,
                    LimbWheel.TEXTURE_SIZE, LimbWheel.TEXTURE_SIZE);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        for (int i = 0; i < wheel.sectorCount(); i++) {
            Limb limb = wheel.sector(i);
            float angle = LimbWheel.sectorAngle(i);
            int x = cx + Math.round(Mth.cos(angle) * LimbWheel.LABEL_RADIUS);
            int y = cy + Math.round(Mth.sin(angle) * LimbWheel.LABEL_RADIUS) - font.lineHeight / 2;
            graphics.drawCenteredString(font, Component.translatable(LimbWheel.labelKey(limb)), x, y,
                    wheel.isAvailable(limb) ? LimbWheel.TEXT : LimbWheel.TEXT_MISSING);
        }
        Component middle = hovered == null ? Component.translatable("gui.limbbylimb.wheel.cancel") : Component.translatable("gui.limbbylimb.wheel.tear");
        graphics.drawCenteredString(font, middle, cx, cy - font.lineHeight / 2, LimbWheel.TEXT);
        graphics.drawCenteredString(font, title, cx, cy - r - 8 - font.lineHeight, LimbWheel.TEXT);
        graphics.drawCenteredString(font, Component.translatable("gui.limbbylimb.wheel.hint"), cx, cy + r + 8, LimbWheel.TEXT_MISSING);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
            Limb limb = hoveredAt(mouseX, mouseY);
            if (wheel.closesOnRelease(limb)) confirm(limb);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == InputConstants.MOUSE_BUTTON_LEFT) {
            Limb limb = hoveredAt(mouseX, mouseY);
            if (limb != null) confirm(limb);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Chooses {@code limb} (null: nothing) and closes. */
    public void confirm(@Nullable Limb limb) {
        wheel.choose(limb);
        onClose();
    }

    @Nullable
    private Limb hoveredAt(double mouseX, double mouseY) {
        return wheel.hovered(mouseX - width / 2.0, mouseY - height / 2.0);
    }
}
