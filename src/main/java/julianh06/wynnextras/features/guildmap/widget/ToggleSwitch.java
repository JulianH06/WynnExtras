package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.config.ConfigTheme;
import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * WynnExtras' config toggle switch
 */
public class ToggleSwitch extends Widget {
    private static final int TRACK_WIDTH = 26, TRACK_HEIGHT = 12;

    private final String off, on;
    private final BooleanSupplier value;
    private final Consumer<Boolean> onToggle;
    private List<Text> tooltip;

    public ToggleSwitch(String off, String on, BooleanSupplier value, Consumer<Boolean> onToggle) {
        super(0, 0, 120, 14);
        this.off = off;
        this.on = on;
        this.value = value;
        this.onToggle = onToggle;
    }

    public ToggleSwitch tooltip(List<Text> lines) {
        tooltip = List.copyOf(lines);

        return this;
    }

    @Override
    public boolean contains(int mouseX, int mouseY) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
        TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
        boolean val = value.getAsBoolean();
        int tx = x + (width - TRACK_WIDTH) / 2, ty = y + (height - TRACK_HEIGHT) / 2;
        int textY = y + (height - renderer.fontHeight) / 2 + 1;
        int offColor = UiTheme.MUTED, onColor = UiTheme.MUTED;

        if (val) {
            onColor = UiTheme.TEXT;
        } else {
            offColor = UiTheme.TEXT;
        }

        ui.drawTextWithShadow(renderer, off, tx - 5 - renderer.getWidth(off), textY, offColor);
        ui.drawTextWithShadow(renderer, on, tx + TRACK_WIDTH + 5, textY, onColor);

        int track = ConfigTheme.TOGGLE_OFF;

        if (val) {
            track = ConfigTheme.TOGGLE_ON;
        }

        ui.fill(tx, ty, tx + TRACK_WIDTH, ty + TRACK_HEIGHT, ConfigTheme.BORDER_DARK);
        ui.fill(tx + 1, ty + 1, tx + TRACK_WIDTH - 1, ty + TRACK_HEIGHT - 1, track);
        int kx = tx + 1;

        if (val) {
            kx = tx + TRACK_WIDTH - TRACK_HEIGHT + 1;
        }

        int knob = ConfigTheme.GOLD;

        if (hovered) {
            knob = UiTheme.lerpColor(knob, 0xFFFFFFFF, 0.25f);
        }

        ui.fill(kx, ty + 1, kx + TRACK_HEIGHT - 2, ty + TRACK_HEIGHT - 1, ConfigTheme.BORDER_DARK);
        ui.fill(kx + 1, ty + 2, kx + TRACK_HEIGHT - 3, ty + TRACK_HEIGHT - 2, knob);

        if (hovered && tooltip != null) {
            MapTooltipBox.offer(MapTooltipBox.of(tooltip));
        }
    }

    @Override
    protected boolean onClick(int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return false;
        }

        MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
        onToggle.accept(!value.getAsBoolean());

        return true;
    }
}
