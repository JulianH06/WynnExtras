package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.features.buildplanner.gui.ThemedButton;
import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.function.IntSupplier;
import java.util.function.Supplier;

public class SelectionBar extends Widget {
    private static final int WIDTH = 260, HEIGHT = 44;
    private static final int GREEN = 0xFF7BD88F;

    private final Supplier<String> loadout;
    private final IntSupplier count;
    private final ThemedButton apply;
    private final ThemedButton clear;
    private final ThemedButton cancel;

    public SelectionBar(Supplier<String> loadout, IntSupplier count, Runnable onApply, Runnable onClear, Runnable onCancel) {
        super(0, 0, WIDTH, HEIGHT);
        this.loadout = loadout;
        this.count = count;
        apply = new ThemedButton(0, 0, 80, 16, Text.literal("Apply"), onApply);
        clear = new ThemedButton(0, 0, 80, 16, Text.literal("Clear"), onClear);
        cancel = new ThemedButton(0, 0, 80, 16, Text.literal("Cancel"), onCancel);
        apply.setHoverText(Text.literal("Apply the loadout to the picked territories"));
        addChild(apply);
        addChild(clear);
        addChild(cancel);
        setVisible(false);
    }

    /** Centred at the bottom of the screen, above {@code bottomInset} (the rail when it sits at the bottom) */
    public void update(int screenWidth, int screenHeight, int bottomInset) {
        setBounds((screenWidth - WIDTH) / 2, screenHeight - bottomInset - HEIGHT - 6, WIDTH, HEIGHT);
        apply.setBounds(x + 5, y + HEIGHT - 21, 80, 16);
        clear.setBounds(x + 90, y + HEIGHT - 21, 80, 16);
        cancel.setBounds(x + 175, y + HEIGHT - 21, 80, 16);
        apply.setEnabled(count.getAsInt() > 0);
    }

    @Override
    public boolean contains(int mouseX, int mouseY) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
        TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
        UiTheme.drawPanel(ctx, ui, x, y, width, height);
        int n = count.getAsInt();
        String picked = n + " territor";

        if (n == 1) {
            picked = picked + "y";
        } else {
            picked = picked + "ies";
        }

        String line = renderer.trimToWidth(loadout.get(), width - 20 - renderer.getWidth(picked)) + ": " + picked;
        ui.drawTextWithShadow(renderer, line, x + 6, y + 6, GREEN);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!visible) {
            return false;
        }

        return super.mouseClicked(mx, my, button) || contains((int) mx, (int) my);
    }
}
