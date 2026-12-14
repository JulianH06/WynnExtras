package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.features.guildmap.data.GuildUsage;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.List;
import java.util.function.IntUnaryOperator;

public class TerritoryUsagePopup extends MovableModal {
    public static final int WIDTH = 168;
    private static final long REFRESH_NANOS = 500_000_000L;
    private static final int ROW = 12;
    private static final String[] NAMES = {"Emerald", "Ore", "Crop", "Wood", "Fish"};

    private final Rows rows;
    private GuildUsage.Totals totals;
    private long refreshedAt;

    public TerritoryUsagePopup(int x, int y, IntUnaryOperator colorOf) {
        super("Usage", x, y, WIDTH, 18 + 6 + ROW * NAMES.length + 6, LayoutBox.column().align(LayoutBox.Align.STRETCH));
        rows = new Rows(colorOf);
        body().add(rows, 0, 1);
        resizable(false);
    }

    @Override
    public boolean contains(int mouseX, int mouseY) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    public void update() {
        long now = System.nanoTime();

        if (!visible || totals != null && now - refreshedAt < REFRESH_NANOS) {
            return;
        }

        refreshedAt = now;
        totals = GuildUsage.compute();

        if (totals.territoryName() != null) {
            title(totals.territoryName() + " usage");
        }
    }

    public List<Text> hoveredTooltip() {
        if (!visible) {
            return null;
        }

        return rows.hoverLines;
    }

    private final class Rows extends Widget {
        private final IntUnaryOperator colorOf;
        private List<Text> hoverLines;

        Rows(IntUnaryOperator colorOf) {
            super(0, 0, WIDTH, ROW * NAMES.length);
            this.colorOf = colorOf;
        }

        @Override
        public boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        }

        @Override
        protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
            hoverLines = null;

            if (totals == null || totals.territory() == null) {
                return;
            }

            for (int i = 0; i < NAMES.length; i++) {
                String type = GuildUsage.RESOURCES.get(i);
                long own = totals.territory().getOrDefault(type, 0L);
                long produced = totals.production().get(type);
                int top = y + i * ROW;
                int color = UiTheme.TEXT;

                if (own <= 0) {
                    color = UiTheme.MUTED;
                }

                String amounts = UsagePanel.compact(own) + " / " + UsagePanel.compact(produced);
                String share = UsagePanel.share(own, produced);
                ui.drawTextWithShadow(renderer, NAMES[i], x, top + 2, colorOf.applyAsInt(i));
                ui.drawTextWithShadow(renderer, amounts, x + 44, top + 2, color);
                ui.drawTextWithShadow(renderer, share, x + width - renderer.getWidth(share) - 1, top + 2, color);

                if (hovered && mouseY >= top && mouseY < top + ROW) {
                    hoverLines = List.of(
                            Text.literal(NAMES[i]).withColor(colorOf.applyAsInt(i) & 0xFFFFFF),
                            Text.literal("This territory uses " + UsagePanel.full(own) + " / h"),
                            Text.literal("The guild produces " + UsagePanel.full(produced) + " / h"),
                            Text.literal("Share: " + share).withColor(UiTheme.MUTED & 0xFFFFFF));
                }
            }
        }
    }
}
