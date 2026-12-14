package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.List;

/** A port of SlateUI's TextLabel, with some minor changes */
public class TextLabel extends Widget {
    public enum Align { LEFT, CENTER, RIGHT }

    private Text text;
    private int color = UiTheme.TEXT;
    private boolean shadow = true;
    private Align align = Align.LEFT;
    private List<Text> tooltip;

    public TextLabel(String text) {
        this(Text.literal(text));
    }

    public TextLabel(Text text) {
        super(0, 0, 0, 12);
        this.text = text;
        fitWidth();
    }

    public TextLabel text(String text) {
        return text(Text.literal(text));
    }

    public TextLabel text(Text text) {
        this.text = text; return this;
    }

    public Text text() {
        return text;
    }

    public TextLabel color(int argb) {
        this.color = argb; return this;
    }

    public TextLabel secondary() {
        this.color = UiTheme.MUTED;

        return this; 
    }

    public TextLabel shadow(boolean shadow) {
        this.shadow = shadow;

        return this;
    }

    public TextLabel align(Align align) {
        this.align = align;
        
        return this;
    }

    public TextLabel tooltip(List<Text> lines) {
        this.tooltip = lines == null ? null : List.copyOf(lines);
        
        return this;
    }

    /** Sets the width to exactly fit the current text. */
    public TextLabel fitWidth() {
        setSize(MinecraftClient.getInstance().textRenderer.getWidth(text) + 1, height);

        return this;
    }

    public List<Text> hoveredTooltip() {
        return hovered ? tooltip : null;
    }

    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
        TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
        String shown = text.getString();
        Text drawn = text;

        if (renderer.getWidth(text) > width) {
            shown = renderer.trimToWidth(shown, Math.max(0, width - renderer.getWidth("..."))) + "...";
            drawn = Text.literal(shown).setStyle(text.getStyle());
        }

        int textWidth = renderer.getWidth(drawn);

        int textX = switch (align) {
            case LEFT -> x;
            case CENTER -> x + (width - textWidth) / 2;
            case RIGHT -> x + width - textWidth;
        };

        int textY = y + (height - renderer.fontHeight) / 2 + 1;
        ui.drawText(renderer, drawn, textX, textY, color, shadow);
    }
}
