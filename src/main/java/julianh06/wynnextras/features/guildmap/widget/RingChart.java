package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.utils.UI.Widget;
import julianh06.wynnextras.utils.colors.CustomColor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** A port of SlateUI's RingChart */
public class RingChart extends Widget {
    public record Slice(String label, double value, int color) {}

    private static final int STEPS_PER_TURN = 96;

    private List<Slice> slices = List.of();
    private String centerText = "";
    private float thicknessRatio = 0.28f;
    private int hoveredSlice = -1;

    public RingChart() {
        super(0, 0, 120, 120);
    }

    public RingChart data(List<Slice> slices) {
        this.slices = List.copyOf(slices);
        
        return this;
    }

    public RingChart centerText(String text) {
        this.centerText = text == null ? "" : text;
        
        return this;
    }

    public RingChart thickness(float ratioOfRadius) {
        this.thicknessRatio = Math.clamp(ratioOfRadius, 0.05f, 1f);
        
        return this;
    }

    public List<Text> hoveredTooltip() {
        if (hoveredSlice < 0 || hoveredSlice >= slices.size()) {
            return null;
        }

        Slice slice = slices.get(hoveredSlice);
        double total = total();
        String percent = total <= 0 ? "" : String.format(" (%.0f%%)", slice.value / total * 100);

        return List.of(Text.literal(slice.label + percent));
    }

    private double total() {
        double total = 0;

        for (Slice s : slices) {
            total += Math.max(0, s.value);
        }

        return total;
    }

    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
        float radius = Math.min(width, height) / 2f;
        float cx = x + width / 2f, cy = y + height / 2f;
        float thickness = Math.max(2f, radius * thicknessRatio);
        float mid = radius - thickness / 2f;
        double total = total();

        hoveredSlice = -1;
        double dx = mouseX - cx, dy = mouseY - cy;
        double distance = Math.sqrt(dx * dx + dy * dy);
        double mouseAngle = (Math.atan2(dy, dx) + Math.PI / 2 + Math.PI * 2) % (Math.PI * 2);

        if (total <= 0) {
            arc(cx, cy, mid, thickness, 0, Math.PI * 2, UiTheme.BORDER);
        } else {
            double start = 0;

            for (int i = 0; i < slices.size(); i++) {
                double sweep = Math.max(0, slices.get(i).value) / total * Math.PI * 2;

                if (sweep <= 0) {
                    continue;
                }

                boolean hover = distance >= radius - thickness && distance <= radius
                        && mouseAngle >= start && mouseAngle < start + sweep;
                
                        if (hover) {
                    hoveredSlice = i;
                }

                int color = slices.get(i).color;
                arc(cx, cy, mid, hover ? thickness + 2 : thickness, start, sweep, hover ? UiTheme.lerpColor(color, 0xFFFFFFFF, 0.2f) : color);
                start += sweep;
            }
        }

        if (!centerText.isEmpty()) {
            var renderer = MinecraftClient.getInstance().textRenderer;
            ui.drawCenteredTextWithShadow(renderer, centerText, Math.round(cx), Math.round(cy - 4), UiTheme.TEXT);
        }
    }

    private void arc(float cx, float cy, float radius, float thickness, double start, double sweep, int argb) {
        CustomColor color = new CustomColor(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24);
        int steps = Math.max(2, (int) Math.ceil(sweep / (Math.PI * 2) * STEPS_PER_TURN));
        double step = sweep / steps;

        for (int i = 0; i < steps; i++) {
            double a0 = start + i * step - 0.004, a1 = start + (i + 1) * step + 0.004;
            ui.drawLine(cx + (float) (Math.sin(a0) * radius), cy - (float) (Math.cos(a0) * radius), cx + (float) (Math.sin(a1) * radius), cy - (float) (Math.cos(a1) * radius), thickness, color);
        }
    }

    public static final class Builder {
        private final List<Slice> slices = new ArrayList<>();

        public Builder add(String label, double value, int color) {
            slices.add(new Slice(label, value, color));

            return this;
        }

        public List<Slice> build() {
            return List.copyOf(slices);
        }
    }
}
