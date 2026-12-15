package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.utils.render.SubpixShapeRenderer;
import julianh06.wynnextras.features.buildplanner.gui.PlannerSlider;
import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.features.guildmap.data.UpgradeCosts;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Ported from RueaES' calculator */
public class CalculatorPopup extends MovableModal {
    private static final int WIDTH = 210, TABS_HEIGHT = 24, ROW = 12, COLUMN_GAP = 6;
    private static final int MAX_LINKS = 6, MAX_CONNS = 32;
    private static final int OK_COLOR = 0xFF55FF55, WARN_COLOR = 0xFFFFD166;

    // RueaES upgrades.json
    private static final double[] DAMAGE = {1, 1.4, 1.8, 2.2, 2.6, 3, 3.4, 3.8, 4.2, 4.6, 5, 5.4};
    private static final double[] ATTACK = {1, 1.5, 2, 2.5, 3.2, 4, 5, 6, 7.2, 7.6, 8.4, 9.4};
    private static final double[] HEALTH = {1, 1.5, 2, 2.5, 3.2, 4, 5, 6.2, 7.4, 8.6, 9.8, 11};
    private static final double[] DEFENCE = {1, 4, 5.5, 6.25, 7, 7.5, 7.9, 8.2, 8.4, 8.6, 8.8, 9};
    private static final double[] EFFICIENT_RESOURCES = {1, 1.5, 2, 2.5, 3, 3.5, 4};
    private static final double[] EFFICIENT_EMERALDS = {1, 1.35, 2, 4};
    private static final double[] RATE_SECONDS = {4, 3, 2, 1};
    private static final String[] LEVEL_NAMES = {"Very Low", "Low", "Medium", "High", "Very High"};
    private static final int[] LEVEL_COLORS = {0xFF55FF55, 0xFFFFFF55, 0xFFFFAA00, 0xFFFF5555, 0xFFAA0000};

    // Tower state, as RueaES starts it: two links and two externals
    private static int damage, attack, health, defence, aura, volley;
    private static int links = 2, conns = 2;
    private static boolean hq;

    // Generation state
    private static int efficientResources, resourceRate, efficientEmeralds, emeraldRate, treasury;
    // Territories make one of three base amounts; the sliders pick an index into these
    private static final int[] BASE_RESOURCES = {900, 3600, 7200};
    private static final int[] BASE_EMERALDS = {1800, 9000, 18000};
    private static int baseResource = 1, baseEmerald = 1;
    private static boolean chartEmeralds;

    private final IconSwitch tabs;
    private final TowerPage towerPage = new TowerPage();
    private final GenerationPage generationPage = new GenerationPage();
    private List<Text> tooltip;

    public CalculatorPopup(int x, int y) {
        super("Calculator", x, y, WIDTH, 200, LayoutBox.column().gap(3).align(LayoutBox.Align.STRETCH));
        tabs = new IconSwitch(List.of(
                new IconSwitch.Item(new ItemStack(Items.IRON_SWORD), "Tower: stats from upgrades and links"),
                new IconSwitch.Item(new ItemStack(Items.EMERALD), "Generation: production upgrades against their cost")),
                0, this::showTab);
        body().add(tabs, TABS_HEIGHT, 0);
        body().add(towerPage, towerPage.getHeight(), 0);
        body().add(generationPage, generationPage.getHeight(), 0);
        resizable(false);
        showTab(0);
    }

    private void showTab(int index) {
        towerPage.setVisible(index == 0);
        generationPage.setVisible(index == 1);
        body().clear();
        body().add(tabs, TABS_HEIGHT, 0);
        Widget page = towerPage;

        if (index == 1) {
            page = generationPage;
        }

        body().add(page, page.getHeight(), 0);
        setSize(WIDTH, 18 + 6 + TABS_HEIGHT + 3 + page.getHeight() + 6);
    }

    /** What the pointer is over, for the screen to draw on top */
    public List<Text> hoveredTooltip() {
        if (!visible) {
            return null;
        }

        return tooltip;
    }

    @Override
    public boolean contains(int mouseX, int mouseY) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    @Override
    protected void drawBackground(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
        tooltip = null;
        super.drawBackground(ctx, mouseX, mouseY, tickDelta);
    }

    private abstract class Page extends Widget {
        private record Row(String label, PlannerSlider slider, IntSupplier shown, java.util.function.Supplier<String> value,
                           java.util.function.BooleanSupplier enabled) {}

        private final List<Row> rows = new ArrayList<>();

        Page(int height) {
            super(0, 0, WIDTH, height);
        }

        void row(String label, IntSupplier value, int max, IntConsumer set, java.util.function.Supplier<String> text) {
            row(label, value, max, set, text, () -> true);
        }

        void row(String label, IntSupplier value, int max, IntConsumer set, java.util.function.Supplier<String> text,
                 java.util.function.BooleanSupplier enabled) {
            PlannerSlider slider = new PlannerSlider(0, 0, 10, ROW - 2, value, () -> max, set);
            rows.add(new Row(label, slider, value, text, enabled));
            addChild(slider);
        }

        int rowsHeight() {
            return rows.size() * ROW;
        }

        @Override
        public boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        }

        /** Where the sliders start: after the widest label, measured at the GUI scale the text is drawn at */
        int labelColumn() {
            TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
            int widest = 0;

            for (Row r : rows) {
                widest = Math.max(widest, textWidth(renderer, r.label()));
            }

            return widest + COLUMN_GAP;
        }

        private int valueColumn() {
            TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
            int widest = textWidth(renderer, "000");

            for (Row r : rows) {
                widest = Math.max(widest, textWidth(renderer, r.value().get()));
            }

            return widest + COLUMN_GAP;
        }

        @Override
        protected void drawBackground(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            int labels = labelColumn(), values = valueColumn();

            for (int i = 0; i < rows.size(); i++) {
                Row r = rows.get(i);
                boolean on = r.enabled().getAsBoolean();
                r.slider().setBounds(x + labels, y + i * ROW + 1, Math.max(10, width - labels - values), ROW - 2);
                r.slider().setVisible(on);
            }
        }

        @Override
        protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            TextRenderer renderer = MinecraftClient.getInstance().textRenderer;

            for (int i = 0; i < rows.size(); i++) {
                Row r = rows.get(i);
                int top = y + i * ROW + 2;
                int color = UiTheme.MUTED;
                String value = r.value().get();

                if (!r.enabled().getAsBoolean()) {
                    color = UiTheme.DISABLED;
                    value = "-";
                }

                ui.drawTextWithShadow(renderer, r.label(), x, top, color);
                ui.drawTextWithShadow(renderer, value, x + width - textWidth(renderer, value), top, UiTheme.TEXT);
            }
        }

        int textWidth(TextRenderer renderer, String text) {
            return Math.round(renderer.getWidth(text) * ui.getScaleFactorF());
        }

        /** "Label    value" across the page */
        void line(TextRenderer renderer, int top, String label, String value, int color) {
            ui.drawTextWithShadow(renderer, label, x, top, UiTheme.MUTED);
            ui.drawTextWithShadow(renderer, value, x + width - textWidth(renderer, value), top, color);
        }
    }

    // Tower

    private final class TowerPage extends Page {
        private static final int RESULTS = 8;
        private final ToggleSwitch hqSwitch = new ToggleSwitch("Off", "On", () -> hq, v -> hq = v)
                .tooltip(List.of(Text.literal("Headquarters: x1.5, +0.25 and 4 defence points per conn")));

        TowerPage() {
            super(0);
            row("Damage", () -> damage, 11, v -> damage = v, () -> String.valueOf(damage));
            row("Attack", () -> attack, 11, v -> attack = v, () -> String.valueOf(attack));
            row("Health", () -> health, 11, v -> health = v, () -> String.valueOf(health));
            row("Defence", () -> defence, 11, v -> defence = v, () -> String.valueOf(defence));
            row("Tower Aura", () -> aura, 3, v -> aura = v, () -> String.valueOf(aura));
            row("Tower Volley", () -> volley, 3, v -> volley = v, () -> String.valueOf(volley));
            row("Links", () -> links, MAX_LINKS, v -> links = v, () -> String.valueOf(links));
            row("HQ conns", () -> conns, MAX_CONNS, v -> conns = v, () -> String.valueOf(conns), () -> hq);
            addChild(hqSwitch);
            setSize(WIDTH, rowsHeight() + ROW + 4 + RESULTS * 10);
        }

        @Override
        protected void drawBackground(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            super.drawBackground(ctx, mouseX, mouseY, tickDelta);
            int labels = Math.max(labelColumn(), textWidth(MinecraftClient.getInstance().textRenderer, "Headquarters") + COLUMN_GAP);
            hqSwitch.setBounds(x + labels, y + rowsHeight(), width - labels, ROW);
        }

        @Override
        protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            super.drawContent(ctx, mouseX, mouseY, tickDelta);
            TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
            ui.drawTextWithShadow(renderer, "Headquarters", x, y + rowsHeight() + 2, UiTheme.MUTED);
            int top = y + rowsHeight() + ROW + 4;

            // RueaES' ComputeTowerStats
            double link = 1;

            if (links > 0) {
                link = 1 + 0.3 * links;
            }

            double external = 1;
            int externals = Math.max(conns, 0);

            if (hq) {
                external = 1.5 + 0.25 * externals;
            }

            double damageLow = 1000 * at(DAMAGE, damage) * link * external;
            double damageHigh = 1500 * at(DAMAGE, damage) * link * external;
            double attackSpeed = 0.5 * at(ATTACK, attack);
            double hp = 300000 * at(HEALTH, health) * link * external;
            double def = 0.1 * at(DEFENCE, defence);
            double dps = attackSpeed * (damageLow + damageHigh) / 2;
            double ehp = hp;

            if (def < 0.999) {
                ehp = hp / (1 - def);
            }

            int points = damage + attack + health + defence + aura + volley;

            if (aura > 0) {
                points += 4 + aura;
            }

            if (volley > 0) {
                points += 2 + volley;
            }

            if (hq) {
                points += externals * 4;
            }

            int level = levelOf(points);

            if (hq && level < 4) {
                level++;
            }

            line(renderer, top, "Damage", big(damageLow) + " - " + big(damageHigh), UiTheme.TEXT);
            line(renderer, top + 10, "Attack", String.format("%.1f /s", attackSpeed), UiTheme.TEXT);
            line(renderer, top + 20, "Health", big(hp), UiTheme.TEXT);
            line(renderer, top + 30, "Defence", String.format("%.2f%%", def * 100), UiTheme.TEXT);
            line(renderer, top + 40, "Avg DPS", big(dps) + " (Wynn " + big(dps * 2) + ")", WARN_COLOR);
            line(renderer, top + 50, "EHP", big(ehp), OK_COLOR);
            line(renderer, top + 60, "Bonus", String.format("links x%.2f  HQ x%.2f", link, external), UiTheme.MUTED);
            line(renderer, top + 70, "Level", LEVEL_NAMES[level] + " (" + points + ")", LEVEL_COLORS[level]);
        }
    }

    private static int levelOf(int points) {
        if (points >= 49) {
            return 4;
        }

        if (points >= 31) {
            return 3;
        }

        if (points >= 19) {
            return 2;
        }

        if (points >= 6) {
            return 1;
        }

        return 0;
    }

    private static double at(double[] values, int level) {
        return values[Math.clamp(level, 0, values.length - 1)];
    }

    private static String big(double value) {
        if (value >= 1_000_000) {
            return String.format("%.2fM", value / 1_000_000);
        }

        if (value >= 10_000) {
            return String.format("%.1fk", value / 1000);
        }

        return String.format("%.0f", value);
    }

    // Generation

    /** One rate and efficiency pair, as RueaES' GenerationPoint: output and upkeep per hour */
    private record Point(int efficient, int rate, double generated, double upkeep) {
        double ratio() {
            if (generated <= 0) {
                return 0;
            }

            return upkeep / generated;
        }
    }

    private static double treasuryMultiplier() {
        return 1 + treasury / 100.0;
    }

    private static Point point(boolean emeralds, int efficient, int rate) {
        if (emeralds) {
            double generated = BASE_EMERALDS[baseEmerald] * EFFICIENT_EMERALDS[efficient] * treasuryMultiplier()
                    * (4 / RATE_SECONDS[rate]);

            return new Point(efficient, rate, generated, cost("Efficient Emeralds", efficient) + cost("Emerald Rate", rate));
        }

        double generated = BASE_RESOURCES[baseResource] * EFFICIENT_RESOURCES[efficient] * treasuryMultiplier()
                * (4 / RATE_SECONDS[rate]);

        return new Point(efficient, rate, generated, cost("Efficient Resources", efficient) + cost("Resource Rate", rate));
    }

    private static long cost(String upgrade, int level) {
        UpgradeCosts.Cost cost = UpgradeCosts.of(upgrade);

        if (cost == null) {
            return 0;
        }

        return cost.at(level);
    }

    private static List<Point> series(boolean emeralds) {
        List<Point> points = new ArrayList<>();
        int efficientLevels = EFFICIENT_RESOURCES.length;

        if (emeralds) {
            efficientLevels = EFFICIENT_EMERALDS.length;
        }

        for (int e = 0; e < efficientLevels; e++) {
            for (int r = 0; r < RATE_SECONDS.length; r++) {
                points.add(point(emeralds, e, r));
            }
        }

        points.sort(Comparator.comparingDouble(Point::generated).thenComparingDouble(Point::upkeep));

        return points;
    }

    private final class GenerationPage extends Page {
        private static final int RESULTS = 6, CHART_HEIGHT = 74, CHART_PAD = 4;
        private final ToggleSwitch chartSwitch = new ToggleSwitch("Resources", "Emeralds", () -> chartEmeralds, v -> chartEmeralds = v)
                .tooltip(List.of(Text.literal("Which production the chart shows")));

        GenerationPage() {
            super(0);
            row("Eff. Resources", () -> efficientResources, 6, v -> efficientResources = v, () -> String.valueOf(efficientResources));
            row("Resource Rate", () -> resourceRate, 3, v -> resourceRate = v, () -> (int) RATE_SECONDS[resourceRate] + "s");
            row("Eff. Emeralds", () -> efficientEmeralds, 3, v -> efficientEmeralds = v, () -> String.valueOf(efficientEmeralds));
            row("Emerald Rate", () -> emeraldRate, 3, v -> emeraldRate = v, () -> (int) RATE_SECONDS[emeraldRate] + "s");
            row("Treasury", () -> treasury, 30, v -> treasury = v, () -> treasury + "%");
            row("Base resources", () -> baseResource, BASE_RESOURCES.length - 1, v -> baseResource = v,
                    () -> String.valueOf(BASE_RESOURCES[baseResource]));
            row("Base emeralds", () -> baseEmerald, BASE_EMERALDS.length - 1, v -> baseEmerald = v,
                    () -> String.valueOf(BASE_EMERALDS[baseEmerald]));
            addChild(chartSwitch);
            setSize(WIDTH, rowsHeight() + 4 + RESULTS * 10 + 4 + ROW + 2 + CHART_HEIGHT);
        }

        private int chartTop() {
            return y + rowsHeight() + 4 + RESULTS * 10 + 4 + ROW + 2;
        }

        @Override
        protected void drawBackground(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            super.drawBackground(ctx, mouseX, mouseY, tickDelta);
            chartSwitch.setBounds(x, chartTop() - ROW - 2, width, ROW);
        }

        @Override
        protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            super.drawContent(ctx, mouseX, mouseY, tickDelta);
            TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
            int top = y + rowsHeight() + 4;
            Point resources = point(false, efficientResources, resourceRate);
            Point emeralds = point(true, efficientEmeralds, emeraldRate);
            line(renderer, top, "Resources", "+" + big(resources.generated()) + " /h", UiTheme.TEXT);
            line(renderer, top + 10, "  cost", big(resources.upkeep()) + " em /h", UiTheme.MUTED);
            line(renderer, top + 20, "  per resource", ratio(resources), UiTheme.MUTED);
            line(renderer, top + 30, "Emeralds", "+" + big(emeralds.generated()) + " /h", OK_COLOR);
            line(renderer, top + 40, "  cost", big(emeralds.upkeep()) + " ore+crop /h", UiTheme.MUTED);
            line(renderer, top + 50, "  per emerald", ratio(emeralds), UiTheme.MUTED);
            drawChart(ctx, renderer, mouseX, mouseY);
        }

        private String ratio(Point p) {
            return String.format("%.3f", p.ratio());
        }

        /**
         * Cost against generation for every rate and efficiency pair: the line joins the cheapest way to reach each
         * output, the dots are every pair, and the chosen one is ringed
         */
        private void drawChart(DrawContext ctx, TextRenderer renderer, int mouseX, int mouseY) {
            int left = x + CHART_PAD, right = x + width - CHART_PAD;
            int top = chartTop() + CHART_PAD, bottom = chartTop() + CHART_HEIGHT - CHART_PAD - 8;
            UiTheme.drawRoundedBox(ctx, ui, x, chartTop(), width, CHART_HEIGHT, UiTheme.withAlpha(UiTheme.SURFACE, 0xC0), UiTheme.BORDER);
            List<Point> points = series(chartEmeralds);
            double maxGenerated = 1, maxUpkeep = 1;

            for (Point p : points) {
                maxGenerated = Math.max(maxGenerated, p.generated());
                maxUpkeep = Math.max(maxUpkeep, p.upkeep());
            }

            int lineColor = 0xFFFFAA55;

            if (chartEmeralds) {
                lineColor = OK_COLOR;
            }

            List<double[]> hull = cheapestHull(points);
            float[] curve = smooth(hull, left, right, top, bottom, maxGenerated, maxUpkeep);

            if (curve.length >= 4) {
                SubpixShapeRenderer.path(ctx, curve, 1.5f, false, lineColor);
            }

            int chosenEfficient = efficientResources, chosenRate = resourceRate;

            if (chartEmeralds) {
                chosenEfficient = efficientEmeralds;
                chosenRate = emeraldRate;
            }

            Point hovered = null;

            for (Point p : points) {
                float sx = (float) (left + (right - left) * p.generated() / maxGenerated);
                float sy = (float) (bottom - (bottom - top) * p.upkeep() / maxUpkeep);
                boolean chosen = p.efficient() == chosenEfficient && p.rate() == chosenRate;
                int dot = UiTheme.MUTED;

                if (chosen) {
                    dot = UiTheme.TEXT;
                    ui.fill(sx - 2.5f, sy - 2.5f, sx + 2.5f, sy + 2.5f, 0xFFFFFFFF);
                }

                ui.fill(sx - 1.5f, sy - 1.5f, sx + 1.5f, sy + 1.5f, dot);

                if (Math.abs(mouseX - sx) <= 3 && Math.abs(mouseY - sy) <= 3) {
                    hovered = p;
                }
            }

            ui.drawTextWithShadow(renderer, "generation ->", right - textWidth(renderer, "generation ->"), bottom + 1, UiTheme.MUTED);
            ui.drawTextWithShadow(renderer, "cost", left, top - 2, UiTheme.MUTED);

            if (hovered != null) {
                String unit = "em";

                if (chartEmeralds) {
                    unit = "ore+crop";
                }

                tooltip = List.of(
                        Text.literal("Efficient " + hovered.efficient() + ", Rate " + hovered.rate()),
                        Text.literal("+" + big(hovered.generated()) + " /h for " + big(hovered.upkeep()) + " " + unit + "/h"),
                        Text.literal("Cost per unit: " + ratio(hovered)).withColor(UiTheme.MUTED & 0xFFFFFF));
            }
        }

        /**
         * The lower convex hull of the pairs: the cheapest cost any mix of upgrades reaches at each output, rising and
         * bending one way, so it has no vertical or horizontal steps
         */
        private static List<double[]> cheapestHull(List<Point> points) {
            List<double[]> sorted = new ArrayList<>();

            for (Point p : points) {
                sorted.add(new double[]{p.generated(), p.upkeep()});
            }

            sorted.sort(Comparator.<double[]>comparingDouble(a -> a[0]).thenComparingDouble(a -> a[1]));
            List<double[]> hull = new ArrayList<>();

            for (double[] p : sorted) {
                if (!hull.isEmpty() && hull.getLast()[0] == p[0]) {
                    continue;
                }

                while (hull.size() >= 2 && cross(hull.get(hull.size() - 2), hull.getLast(), p) <= 0) {
                    hull.removeLast();
                }

                hull.add(p);
            }

            return hull;
        }

        private static double cross(double[] o, double[] a, double[] b) {
            return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0]);
        }

        /** Screen points along a monotone cubic through the hull (Fritsch-Carlson), so the curve never overshoots */
        private float[] smooth(List<double[]> hull, int left, int right, int top, int bottom, double maxX, double maxY) {
            int n = hull.size();

            if (n < 2) {
                return new float[0];
            }

            double[] xs = new double[n], ys = new double[n], slopes = new double[n - 1], tangents = new double[n];

            for (int i = 0; i < n; i++) {
                xs[i] = hull.get(i)[0];
                ys[i] = hull.get(i)[1];
            }

            for (int i = 0; i < n - 1; i++) {
                slopes[i] = (ys[i + 1] - ys[i]) / (xs[i + 1] - xs[i]);
            }

            tangents[0] = slopes[0];
            tangents[n - 1] = slopes[n - 2];

            for (int i = 1; i < n - 1; i++) {
                if (slopes[i - 1] * slopes[i] <= 0) {
                    tangents[i] = 0;
                } else {
                    tangents[i] = 2 / (1 / slopes[i - 1] + 1 / slopes[i]);
                }
            }

            int steps = 10;
            float[] out = new float[((n - 1) * steps + 1) * 2];
            int k = 0;

            for (int i = 0; i < n - 1; i++) {
                double h = xs[i + 1] - xs[i];

                for (int s = 0; s < steps || i == n - 2 && s == steps; s++) {
                    double t = (double) s / steps;
                    double t2 = t * t, t3 = t2 * t;
                    double value = (2 * t3 - 3 * t2 + 1) * ys[i] + (t3 - 2 * t2 + t) * h * tangents[i]
                            + (-2 * t3 + 3 * t2) * ys[i + 1] + (t3 - t2) * h * tangents[i + 1];
                    double at = xs[i] + t * h;
                    out[k++] = ui.sx((float) (left + (right - left) * at / maxX));
                    out[k++] = ui.sy((float) (bottom - (bottom - top) * value / maxY));
                }
            }

            return java.util.Arrays.copyOf(out, k);
        }
    }
}
