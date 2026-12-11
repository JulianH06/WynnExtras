package julianh06.wynnextras.config.configoptions;

import julianh06.wynnextras.utils.render.SubpixTextRenderer;

import julianh06.wynnextras.utils.MinecraftUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.sound.SoundEvents;

import java.util.function.Consumer;

import static julianh06.wynnextras.config.ConfigTheme.*;

public class ButtonOption extends ConfigOption {
    final Consumer<Void> action;
    final String buttonText;

    public ButtonOption(String name, String desc, Consumer<Void> action, String buttonText) {
        super(name, desc);
        this.action = action;
        this.buttonText = buttonText;
    }

    @Override
    public int controlWidth() { return 80; }

    @Override
    public void render(DrawContext ctx, int x, int y, int w, int h, int mx, int my, boolean hovered, int categoryColor) {
        var tr = MinecraftClient.getInstance().textRenderer;
        ctx.fill(x, y, x + w, y + h - 5, hovered ? PARCHMENT_HOVER : PARCHMENT);
        ctx.fill(x, y, x + w, y + 1, BORDER_LIGHT);
        ctx.fill(x, y + h - 6, x + w, y + h - 5, BORDER_DARK);
        drawWrappedTexts(ctx, x, y, w, controlWidth(), name, desc, richDesc, TEXT_LIGHT, TEXT_DIM);

        int bx = x + w - 75, by = y + 12;
        boolean btnHover = mx >= bx && mx < bx + 65 && my >= by && my < by + 20;
        ctx.fill(bx, by, bx + 65, by + 20, BORDER_DARK);
        ctx.fill(bx + 1, by + 1, bx + 64, by + 19, btnHover ? PARCHMENT_HOVER : PARCHMENT);
        SubpixTextRenderer.drawCenteredTextWithShadow(ctx, tr, buttonText, bx + 32, by + 6, TEXT_LIGHT);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int x, int y, int w, int h, int btn) {
        int bx = x + w - 75, by = y + 12;
        if (mx >= bx && mx < bx + 65 && my >= by && my < by + 20) {
            action.accept(null);
            MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
            return true;
        }
        return false;
    }
}
