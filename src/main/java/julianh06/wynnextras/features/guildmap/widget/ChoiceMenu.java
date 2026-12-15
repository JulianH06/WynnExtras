package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

public class ChoiceMenu extends Widget {
    public record Choice(String id, ItemStack icon, String label) {}

    private static final int ROW = 20;
    private static final int PAD = 3;
    private static final float UNFOLD_SPEED = 14;

    private List<Choice> choices;
    private final Consumer<String> onPick;
    private int fullHeight;
    private String selected;
    private Predicate<String> active = id -> false;
    private boolean open, upwards;
    private int anchorY;
    private float unfold;
    private long lastFrame;

    public ChoiceMenu(List<Choice> choices, Consumer<String> onPick) {
        super(0, 0, 90, PAD * 2 + ROW * choices.size());
        this.onPick = onPick;
        setChoices(choices);
        setVisible(false);
    }

    /** Replaces the entries and resizes to fit them */
    public void setChoices(List<Choice> choices) {
        this.choices = List.copyOf(choices);
        this.fullHeight = PAD * 2 + ROW * choices.size();
        TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
        int widest = 0;

        for (Choice c : choices) {
            widest = Math.max(widest, renderer.getWidth(c.label()));
        }

        setSize(PAD * 2 + 22 + widest + 8, fullHeight);
    }

    public ChoiceMenu active(Predicate<String> active) {
        this.active = active;

        return this;
    }

    public void open(int left, int anchorY, boolean upwards, String selected) {
        this.selected = selected;
        this.anchorY = anchorY;
        this.upwards = upwards;
        int top = anchorY;

        if (upwards) {
            top = anchorY - fullHeight;
        }

        setBounds(left, top, width, fullHeight);

        if (!open) {
            open = true;
            lastFrame = 0;
            setVisible(true);
        }
    }

    public void close() {
        open = false;
    }

    public boolean isOpen() {
        return open;
    }

    @Override
    public boolean contains(int mouseX, int mouseY) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
        long now = System.nanoTime();
        float elapsed = 0;

        if (lastFrame != 0) {
            elapsed = (now - lastFrame) / 1e9f;
        }

        lastFrame = now;
        float target = 0;

        if (open) {
            target = 1;
        }

        unfold = UiTheme.approach(unfold, target, UNFOLD_SPEED, elapsed);

        if (!open && unfold <= 0.01f) {
            unfold = 0;
            setVisible(false);

            return;
        }

        int shown = Math.max(1, Math.round(fullHeight * unfold));
        int top = anchorY;

        if (upwards) {
            top = anchorY - shown;
        }

        TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
        UiTheme.drawRoundedBox(ctx, ui, x, top, width, shown, UiTheme.withAlpha(UiTheme.PANEL, 0xF0), UiTheme.BORDER);

        for (int i = 0; i < choices.size(); i++) {
            Choice c = choices.get(i);
            int rowTop = y + PAD + i * ROW;

            if (rowTop < top || rowTop + ROW > top + shown) {
                continue;
            }

            boolean hover = open && hovered && mouseY >= rowTop && mouseY < rowTop + ROW;

            if (c.id().equals(selected) || active.test(c.id())) {
                UiTheme.drawRoundedBox(ctx, ui, x + PAD, rowTop, width - PAD * 2, ROW, UiTheme.hoverBackground(), UiTheme.TEXT);
            } else if (hover) {
                UiTheme.drawRoundedBox(ctx, ui, x + PAD, rowTop, width - PAD * 2, ROW, UiTheme.hoverBackground(), UiTheme.BORDER);
            }

            ui.drawItem(c.icon(), x + PAD + 2, rowTop + 2);
            ui.drawTextWithShadow(renderer, c.label(), x + PAD + 22, rowTop + (ROW - renderer.fontHeight) / 2 + 1, UiTheme.TEXT);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!visible || !open) {
            return false;
        }

        if (!contains((int) mx, (int) my)) {
            close();

            return false;
        }

        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return true;
        }

        int index = ((int) my - y - PAD) / ROW;

        if (index >= 0 && index < choices.size()) {
            MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
            selected = choices.get(index).id();
            close();
            onPick.accept(selected);
        }

        return true;
    }
}
