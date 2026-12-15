package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.config.GuildMapConfig;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.features.buildplanner.gui.PlannerScrollbar;
import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.utils.UI.SmoothScroll;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

public class ColourGuidePanel extends MovableModal {
    public static final int WIDTH = 230;
    private static final int ROW = 11;
    private static final int SHOWN_ROWS = 22;
    private static final int BAR = 4;
    private static final int SWATCH = 8;
    private static final int HEADER = 0xFFFFD27F;

    private final Rows rows = new Rows();

    private record Entry(int swatch, String text) {}

    public ColourGuidePanel(int x, int y) {
        super("Colour guide", x, y, WIDTH, 18 + 6 + SHOWN_ROWS * ROW + 6, LayoutBox.column().align(LayoutBox.Align.STRETCH));
        body().add(rows, 0, 1);
        resizable(false);
    }

    @Override
    public boolean contains(int mouseX, int mouseY) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    private static int hex(String color) {
        try {
            return 0xFF000000 | Integer.parseInt(color.replace("#", "").substring(0, 6), 16);
        } catch (RuntimeException e) {
            return 0xFF808080;
        }
    }

    private static List<Entry> entries() {
        GuildMapConfig c = WynnExtrasConfig.INSTANCE.guildMap;
        List<Entry> out = new ArrayList<>();

        out.add(new Entry(0, "Guild"));
        out.add(new Entry(0xFF5599FF, "The owning guild's colour"));
        out.add(new Entry(0xFFFFAA00, "Dashed outline: on cooldown"));

        out.add(new Entry(0, "Resource"));
        out.add(new Entry(hex(c.colorOre), "Ore"));
        out.add(new Entry(hex(c.colorWood), "Wood"));
        out.add(new Entry(hex(c.colorFish), "Fish"));
        out.add(new Entry(hex(c.colorCrops), "Crops"));
        out.add(new Entry(hex(c.colorNoResource), "Emeralds only"));
        out.add(new Entry(0xFF808080, "Stripes: makes more than one"));

        out.add(new Entry(0, "Throughput"));
        out.add(new Entry(hex(c.colorThroughputLow), "Little passes through"));
        out.add(new Entry(hex(c.colorThroughputOwn), "Traffic with its own guild's resources"));
        out.add(new Entry(hex(c.colorThroughputMixed), "Traffic with a mix of foreign share and own guild resources"));
        out.add(new Entry(hex(c.colorThroughputForeign), "Traffic with other guilds' resources"));

        out.add(new Entry(0, "Defence"));
        out.add(new Entry(hex(c.colorDefenceVeryLow), "Very low"));
        out.add(new Entry(hex(c.colorDefenceLow), "Low"));
        out.add(new Entry(hex(c.colorDefenceMedium), "Medium"));
        out.add(new Entry(hex(c.colorDefenceHigh), "High"));
        out.add(new Entry(hex(c.colorDefenceVeryHigh), "Very high"));

        out.add(new Entry(0, "Production"));
        out.add(new Entry(hex(c.colorProductionEmerald), "Emerald upgrades"));
        out.add(new Entry(hex(c.colorProductionResource), "Resource upgrades"));
        out.add(new Entry(hex(c.colorProductionBoth), "Both"));
        out.add(new Entry(hex(c.colorProductionNone), "None"));
        out.add(new Entry(hex(c.colorProductionAlert), "Storage full or an alert"));
        out.add(new Entry(hex(c.colorProductionStuck), "Upgrades not producing"));

        out.add(new Entry(0, "Treasury"));
        out.add(new Entry(hex(c.colorTreasuryLow), "No bonus yet"));
        out.add(new Entry(hex(c.colorTreasuryMid), "About 10% bonus"));
        out.add(new Entry(hex(c.colorTreasuryHigh), "20% bonus or more"));

        out.add(new Entry(0, "Usage"));
        out.add(new Entry(hex(c.colorUsageLow), "Small upkeep"));
        out.add(new Entry(hex(c.colorUsageMid), "Medium upkeep"));
        out.add(new Entry(hex(c.colorUsageHigh), "Biggest upkeep in its guild"));
        out.add(new Entry(hex(c.colorProductionNone), "No upkeep in this resource"));

        out.add(new Entry(0, "Importance"));
        out.add(new Entry(hex(c.colorImportanceLow), "Safe to lose"));
        out.add(new Entry(hex(c.colorImportanceMid), "Matters"));
        out.add(new Entry(hex(c.colorImportanceHigh), "Most important, such as the HQ"));

        out.add(new Entry(0, "Everywhere"));
        out.add(new Entry(hex(c.colorUnclaimed), "Grey: no guild or no data"));

        return out;
    }

    private final class Rows extends Widget {
        private final SmoothScroll scroll = new SmoothScroll();
        private final PlannerScrollbar scrollbar = new PlannerScrollbar(scroll, 8);
        private int contentHeight = ROW;

        Rows() {
            super(0, 0, WIDTH, ROW);
            addChild(scrollbar);
        }

        @Override
        public boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        }

        private int maxScroll() {
            return Math.max(0, contentHeight - height);
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double delta) {
            if (!visible || !contains((int) mx, (int) my)) {
                return false;
            }

            scroll.move((float) (-delta * ROW * 2), 0, maxScroll());

            return true;
        }

        @Override
        protected void drawBackground(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            scroll.clamp(0, maxScroll());
            scroll.update(tickDelta);
            scrollbar.configure(x + width - BAR, y, BAR, height, maxScroll());
        }

        @Override
        protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            TextRenderer r = MinecraftClient.getInstance().textRenderer;
            List<Entry> entries = entries();
            String mode = WynnExtrasConfig.INSTANCE.guildMap.colorMode;
            int offset = Math.round(scroll.position());
            int top = y - offset;
            ui.enableScissor(x, y, x + width - BAR - 2, y + height);

            for (int i = 0; i < entries.size(); i++) {
                Entry e = entries.get(i);

                // A gap before every mode but the first
                if (e.swatch() == 0 && i > 0) {
                    top += ROW / 2;
                }

                if (top + ROW > y && top < y + height) {
                    if (e.swatch() == 0) {
                        String text = e.text();
                        int color = HEADER;

                        // The mode the map is in now stands out
                        if (text.equals(mode)) {
                            text = text + " (shown)";
                            color = 0xFF7BD88F;
                        }

                        ui.drawTextWithShadow(r, text, x + 2, top + 2, color);
                    } else {
                        ui.fill(x + 6, top + 1, x + 6 + SWATCH, top + 1 + SWATCH, 0xFF000000);
                        ui.fill(x + 7, top + 2, x + 5 + SWATCH, top + SWATCH, e.swatch());
                        ui.drawTextWithShadow(r, e.text(), x + 8 + SWATCH, top + 2, UiTheme.TEXT);
                    }
                }

                top += ROW;
            }

            contentHeight = top + offset - y;
            ui.disableScissor();
        }
    }
}
