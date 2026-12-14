package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.utils.UI.Widget;
import julianh06.wynnextras.utils.render.SubpixShapeRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.List;

/** Ported from SlateEco's UsageRingChart */
public class UsageRings extends Widget {
    public record Ring(String type, String label, long produced, long used, long own, int color) {}

    private static final int OVER_COLOR = 0xFFFF5555;
    private static final float GAP_RATIO = 0.25f;

    private List<Ring> rings = List.of();
    private List<Text> hoverLines;
    private String hoverType;

    public UsageRings() {
        super(0, 0, 120, 120);
    }

    public void rings(List<Ring> rings) {
        this.rings = List.copyOf(rings);
    }

    /** Resource type of the ring under the mouse, null when none */
    public String hoveredType() {
        return hoverType;
    }

    public List<Text> hoveredTooltip() {
        return hoverLines;
    }

    @Override
    public boolean contains(int mouseX, int mouseY) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
        hoverLines = null;
        hoverType = null;

        if (rings.isEmpty()) {
            return;
        }

        float radius = Math.min(width, height) / 2f - 2;
        float cx = x + width / 2f, cy = y + height / 2f;
        float band = radius * 0.7f / rings.size();
        float thickness = Math.max(2f, band * (1 - GAP_RATIO));
        double dx = mouseX - cx, dy = mouseY - cy;
        double distance = Math.sqrt(dx * dx + dy * dy);

        for (int i = 0; i < rings.size(); i++) {
            Ring ring = rings.get(i);
            float outer = radius - i * band;
            float mid = outer - thickness / 2f;
            boolean hover = hovered && distance <= outer && distance >= outer - thickness;
            float drawn = thickness;

            if (hover) {
                drawn = thickness + 1.5f;
                hoverLines = tooltip(ring);
                hoverType = ring.type();
            }

            arc(ctx, cx, cy, mid, drawn, 0, Math.PI * 2, UiTheme.withAlpha(0xFFFFFF, 0x2A));
            double fill = fill(ring);

            if (fill > 0) {
                int color = ring.color();

                if (hover) {
                    color = UiTheme.lerpColor(color, 0xFFFFFFFF, 0.2f);
                }

                arc(ctx, cx, cy, mid, drawn, 0, fill * Math.PI * 2, color);
                double own = 0;

                if (ring.produced() > 0) {
                    own = Math.min(fill, (double) ring.own() / ring.produced());
                }

                if (own > 0) {
                    arc(ctx, cx, cy, mid, drawn, 0, own * Math.PI * 2, UiTheme.lerpColor(color, 0xFFFFFFFF, 0.55f));
                }
            }

            if (ring.used() > ring.produced() && ring.produced() > 0) {
                arc(ctx, cx, cy, mid, drawn, Math.PI * 2 * 0.985, Math.PI * 2 * 0.015, OVER_COLOR);
            }
        }
    }

    private static double fill(Ring ring) {
        if (ring.produced() <= 0) {
            if (ring.used() > 0) {
                return 1;
            }

            return 0;
        }

        return Math.min(1.0, (double) ring.used() / ring.produced());
    }

    private static List<Text> tooltip(Ring ring) {
        String share = "-";

        if (ring.produced() > 0) {
            share = String.format("%.1f%%", ring.used() * 100.0 / ring.produced());
        }

        return List.of(
                Text.literal(ring.label()).withColor(ring.color() & 0xFFFFFF),
                Text.literal("Production: " + UsagePanel.full(ring.produced()) + " / h"),
                Text.literal("Usage: " + UsagePanel.full(ring.used()) + " / h (" + share + ")"),
                Text.literal("Click to show its users on the map").withColor(UiTheme.MUTED & 0xFFFFFF));
    }

    /** Angles start at the top and run clockwise */
    private void arc(DrawContext ctx, float cx, float cy, float radius, float thickness, double start, double sweep, int argb) {
        float scale = ui.getScaleFactorF();
        float top = (float) (start - Math.PI / 2);

        SubpixShapeRenderer.arc(ctx, ui.sx(cx), ui.sy(cy), radius / scale, thickness / scale,
                top, top + (float) sweep, argb);
    }
}
