package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.features.buildplanner.gui.PlannerScrollbar;
import julianh06.wynnextras.features.buildplanner.gui.PlannerSlider;
import julianh06.wynnextras.features.buildplanner.gui.ThemedButton;
import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.features.guildmap.data.GuildUsage;
import julianh06.wynnextras.features.guildmap.data.TerritorySession;
import julianh06.wynnextras.features.guildmap.data.TerritorySession.QuickAction;
import julianh06.wynnextras.features.guildmap.data.UpgradeCosts;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.utils.UI.SmoothScroll;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * Port of SlateEco's QuickPopup 
 */
public class QuickPopup extends MovableModal {
    public static final int WIDTH = 176;
    private static final int CELL = 20, GAP = 2, SECTION_LABEL = 11;
    private static final int STATUS_HEIGHT = 10, TABS_HEIGHT = 24;
    private static final int OK_COLOR = 0xFF7BD88F, WARN_COLOR = 0xFFFFD166, ERROR_COLOR = 0xFFFF5555;

    private final TextLabel status = new TextLabel("");
    private final IconSwitch tabs;
    private static boolean routesOpen;
    private Predicate<String> owned = name -> false;
    private Consumer<String> openTerritory = name -> { ; };
    private ToIntFunction<String> resourceColor = type -> UiTheme.TEXT;
    private final ThemedButton usageButton;
    private Runnable toggleUsage = () -> { ; };
    private BooleanSupplier usageOpen = () -> false;
    private RoutePage routePage;
    private final Pages pages = new Pages();
    private int tab;

    public QuickPopup(int x, int y) {
        super("", x, y, WIDTH, 120, LayoutBox.column().gap(3).align(LayoutBox.Align.STRETCH));
        tabs = new IconSwitch(List.of(
                new IconSwitch.Item(new ItemStack(Items.IRON_SWORD), "Tower upgrades"),
                new IconSwitch.Item(new ItemStack(Items.NETHER_STAR), "Bonuses"),
                new IconSwitch.Item(new ItemStack(Items.COMPASS), "Trading style and borders"),
                new IconSwitch.Item(new ItemStack(Items.GOLD_NUGGET), "Tax and ally tax"),
                new IconSwitch.Item(new ItemStack(Items.EMERALD), "Resources")),
                0, this::showTab);
        status.secondary();
        body().add(status, STATUS_HEIGHT, 0);
        body().add(tabs, TABS_HEIGHT, 0);
        body().add(pages, 0, 1);
        resizable(false);
        usageButton = new ThemedButton(0, 0, 14, 14, Text.empty(), () -> toggleUsage.run());
        usageButton.setItemIcon(GuildMapIcons.byUsage());
        addChild(usageButton);
        showTab(0);
    }

    @Override
    public boolean contains(int mouseX, int mouseY) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    public QuickPopup routeActions(Predicate<String> owned, Consumer<String> openTerritory) {
        this.owned = owned;
        this.openTerritory = openTerritory;

        return this;
    }

    public QuickPopup usageToggle(BooleanSupplier usageOpen, Runnable toggleUsage) {
        this.usageOpen = usageOpen;
        this.toggleUsage = toggleUsage;

        return this;
    }

    public QuickPopup resourceColors(ToIntFunction<String> resourceColor) {
        this.resourceColor = resourceColor;

        return this;
    }

    public List<String> hoveredRoute() {
        if (!visible || routePage == null || !routePage.routeHovered()) {
            return null;
        }

        TerritorySession.Route route = TerritorySession.route();

        if (route == null || route.path().isEmpty()) {
            return null;
        }

        return route.path();
    }

    public String hoveredRouteTerritory() {
        if (!visible || routePage == null || !routePage.isVisible()) {
            return null;
        }

        return routePage.hoveredRow;
    }

    /** Follows the session: title, status line and the shown values */
    public void update() {
        String territory = TerritorySession.territory();

        if (territory == null) {
            if (visible) {
                setVisible(false);
            }

            return;
        }

        title(territory);
        usageButton.setBounds(x + width - 33, y + 2, 14, 14);
        usageButton.setSelected(usageOpen.getAsBoolean());
        String hint = "Show this territory's usage";

        if (usageOpen.getAsBoolean()) {
            hint = "Hide this territory's usage";
        }

        usageButton.setHoverText(Text.literal(hint));

        if (tab == 2 && routePage.wantedHeight() != routePage.getHeight()) {
            routePage.setSize(WIDTH, routePage.wantedHeight());
            showTab(2);
        }
        TerritorySession.Status s = TerritorySession.status();
        int pending = TerritorySession.pending();

        if (s == TerritorySession.Status.STALLED) {
            status.text("Stopped: server not responding").color(ERROR_COLOR);
        } else if (s == TerritorySession.Status.WORKING && pending > 0) {
            status.text("Saving " + pending + " change" + plural(pending) + "...").color(WARN_COLOR);
        } else if (s == TerritorySession.Status.WORKING) {
            status.text("Talking to the server...").color(WARN_COLOR);
        } else {
            status.text("Up to date").color(OK_COLOR);
        }
    }

    private static String plural(int n) {
        if (n == 1) {
            return "";
        }

        return "s";
    }

    private void showTab(int index) {
        tab = index;
        pages.show(index);
        setSize(WIDTH, 18 + 6 + STATUS_HEIGHT + TABS_HEIGHT + 6 + pages.heightOf(index) + 4);
    }

    private static boolean shiftDown() {
        long handle = MinecraftClient.getInstance().getWindow().getHandle();

        return GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
    }

    /** Holds the four tab pages and shows one */
    private final class Pages extends Widget {
        private final List<Widget> all = new ArrayList<>();

        Pages() {
            super(0, 0, WIDTH, 100);
            all.add(new LevelGrid(List.of(new Section(null, TerritorySession.GROUP_TOWER))));
            all.add(new LevelGrid(List.of(
                    new Section("Tower", TerritorySession.GROUP_TOWER_BONUS),
                    new Section("Territory", TerritorySession.GROUP_TERRITORY_BONUS),
                    new Section("Resources", TerritorySession.GROUP_RESOURCE_BONUS))));
            routePage = new RoutePage();
            all.add(routePage);
            all.add(new TaxPage());
            all.add(new ResourcesPage());

            for (Widget w : all) {
                addChild(w);
            }
        }

        void show(int index) {
            for (int i = 0; i < all.size(); i++) {
                all.get(i).setVisible(i == index);
            }
        }

        int heightOf(int index) {
            return all.get(index).getHeight();
        }

        @Override
        protected void onResize(int newWidth, int newHeight) {
            if (all == null) {
                return;
            }

            for (Widget w : all) {
                w.setBounds(x, y, newWidth, w.getHeight());
            }
        }

        @Override
        public boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        }

        @Override
        protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            onResize(width, height);
        }
    }

    private record Section(String title, int group) {}

    /** Upgrade or bonus cells: item, level in the corner; left click raises, right click lowers */
    private static final class LevelGrid extends Widget {
        private final List<Section> sections;

        LevelGrid(List<Section> sections) {
            super(0, 0, WIDTH, 0);
            this.sections = sections;
            int h = 0;

            for (Section s : sections) {
                if (s.title() != null) {
                    h += SECTION_LABEL;
                }

                h += CELL + GAP;
            }

            setSize(WIDTH, h);
        }

        @Override
        public boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        }

        /** Each section's cells in one row, so the hit test and the drawing agree */
        private List<int[]> cells() {
            List<int[]> out = new ArrayList<>();
            int top = y;

            for (Section s : sections) {
                if (s.title() != null) {
                    top += SECTION_LABEL;
                }

                int column = 0;

                for (int i = 0; i < TerritorySession.ACTIONS.size(); i++) {
                    if (TerritorySession.ACTIONS.get(i).group() == s.group()) {
                        out.add(new int[]{i, x + column * (CELL + GAP), top});
                        column++;
                    }
                }

                top += CELL + GAP;
            }

            return out;
        }

        @Override
        protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
            int top = y;

            for (Section s : sections) {
                if (s.title() != null) {
                    ui.drawTextWithShadow(renderer, s.title(), x, top + 1, UiTheme.MUTED);
                    top += SECTION_LABEL;
                }

                top += CELL + GAP;
            }

            for (int[] c : cells()) {
                QuickAction action = TerritorySession.ACTIONS.get(c[0]);
                int cx = c[1], cy = c[2];
                boolean hover = hovered && mouseX >= cx && mouseX < cx + CELL && mouseY >= cy && mouseY < cy + CELL;
                int level = TerritorySession.level(action);
                int border = UiTheme.BORDER;

                if (hover) {
                    border = UiTheme.TEXT;
                }

                UiTheme.drawRoundedBox(ctx, ui, cx, cy, CELL, CELL, UiTheme.withAlpha(UiTheme.SURFACE, 0xD0), border);
                ui.drawItem(GuildMapIcons.upgrade(action.id()), cx + 2, cy + 2);
                String text = Integer.toString(level);
                int color = UiTheme.MUTED;

                if (level > 0) {
                    color = UiTheme.TEXT;
                }

                ui.drawTextWithShadow(renderer, text, cx + CELL - renderer.getWidth(text) - 1, cy + CELL - 8, color);

                if (hover) {
                    MapTooltipBox.offer(MapTooltipBox.of(tooltip(action, level)));
                }
            }
        }

        private static List<Text> tooltip(QuickAction action, int level) {
            int max = TerritorySession.maxLevel(action);
            List<Text> lines = new ArrayList<>();
            lines.add(Text.literal(action.label()));
            lines.add(Text.literal("Level " + level + " / " + max).withColor(UiTheme.MUTED & 0xFFFFFF));
            UpgradeCosts.Cost cost = UpgradeCosts.of(action.menuName());

            if (cost != null) {
                String resource = GuildUsage.displayName(cost.resource());
                lines.add(Text.literal("Upkeep: " + UsagePanel.full(cost.at(level)) + " " + resource + " / h"));

                if (level < max) {
                    lines.add(Text.literal("Next level: " + UsagePanel.full(cost.at(level + 1)) + " " + resource + " / h")
                            .withColor(UiTheme.MUTED & 0xFFFFFF));
                }
            }

            return lines;
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!visible || !contains((int) mx, (int) my)) {
                return false;
            }

            for (int[] c : cells()) {
                if (mx < c[1] || mx >= c[1] + CELL || my < c[2] || my >= c[2] + CELL) {
                    continue;
                }

                int delta = 0;

                if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                    delta = 1;
                } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                    delta = -1;
                }

                if (delta != 0) {
                    MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
                    TerritorySession.level(TerritorySession.ACTIONS.get(c[0]), delta);
                }

                return true;
            }

            return true;
        }
    }

    /**
     * Route tax with the style and borders switches; shift-click applies to every territory. The Routes button lists
     * the path to the headquarters: own territories open on click, and hovering lights the path up on the map
     */
    private final class RoutePage extends Widget {
        private static final int LIST_TOP = 74, ROW = 12, MAX_ROWS = 6, BAR = 4;

        private final TextLabel routeTax = new TextLabel("");
        private final ToggleSwitch style;
        private final ToggleSwitch borders;
        private final ThemedButton routes;
        private final SmoothScroll scroll = new SmoothScroll();
        private final PlannerScrollbar scrollbar = new PlannerScrollbar(scroll, 8);
        private List<String> lastPath = List.of();
        private boolean overList;
        private String hoveredRow;

        RoutePage() {
            super(0, 0, WIDTH, LIST_TOP - 4);
            List<Text> hint = List.of(Text.literal("Shift-click to apply to every territory"));
            style = new ToggleSwitch("Cheapest", "Fastest", () -> current() != null && current().fastest(),
                    want -> TerritorySession.style(want, shiftDown())).tooltip(hint);
            borders = new ToggleSwitch("Open", "Closed", () -> current() != null && current().closed(),
                    want -> TerritorySession.borders(want, shiftDown())).tooltip(hint);
            routes = new ThemedButton(0, 0, WIDTH, 16, Text.literal("Routes"), () -> routesOpen = !routesOpen);
            routes.setHoverText(Text.literal("The trading route to your headquarters"));
            routeTax.secondary();
            addChild(routeTax);
            addChild(style);
            addChild(borders);
            addChild(routes);
            addChild(scrollbar);
        }

        private static TerritorySession.Route current() {
            return TerritorySession.route();
        }

        private List<String> path() {
            TerritorySession.Route route = current();

            if (route == null) {
                return List.of();
            }

            return route.path();
        }

        /** Its height follows the route list, open or closed */
        int wantedHeight() {
            if (!routesOpen) {
                return LIST_TOP - 4;
            }

            return LIST_TOP + listHeight() + 2;
        }

        /** Long routes show {@link #MAX_ROWS} rows at a time and scroll */
        private int listHeight() {
            return Math.max(1, Math.min(MAX_ROWS, path().size())) * ROW;
        }

        private int maxScroll() {
            return Math.max(0, path().size() * ROW - listHeight());
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double delta) {
            if (!visible || !routesOpen || !contains((int) mx, (int) my) || my < y + LIST_TOP) {
                return false;
            }

            scroll.move((float) (-delta * ROW), 0, maxScroll());

            return true;
        }

        boolean routeHovered() {
            return visible && (routes.isHovered() || overList);
        }

        @Override
        public boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        }

        @Override
        protected void drawBackground(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            TerritorySession.Route route = current();
            String text = "Reading the trading route...";

            if (route != null) {
                text = "Route tax: " + route.tax();
            }

            routeTax.text(text);
            routeTax.setBounds(x, y, width, 10);
            style.setBounds(x, y + 16, width, 14);
            borders.setBounds(x, y + 36, width, 14);
            routes.setBounds(x, y + 54, width, 16);
            style.setEnabled(route != null);
            borders.setEnabled(route != null);
            routes.setEnabled(route != null);
            String arrow = "\u25B8";

            if (routesOpen) {
                arrow = "\u25BE";
            }

            routes.setMessage(Text.literal("Routes (" + path().size() + ") " + arrow));
            List<String> path = path();

            // A different route starts again from its top
            if (!path.equals(lastPath)) {
                lastPath = path;
                scroll.jump(0);
            }

            int max = 0;

            if (routesOpen) {
                max = maxScroll();
            }

            scroll.clamp(0, max);
            scroll.update(tickDelta);
            scrollbar.configure(x + width - BAR, y + LIST_TOP, BAR, listHeight(), max);
        }

        @Override
        protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            overList = false;
            hoveredRow = null;

            if (!routesOpen) {
                return;
            }

            TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
            List<String> path = path();
            int top = y + LIST_TOP;
            int bottom = top + listHeight();
            overList = hovered && mouseY >= top;

            if (path.isEmpty()) {
                ui.drawTextWithShadow(renderer, "No route read yet", x + 2, top + 2, UiTheme.MUTED);

                return;
            }

            int offset = Math.round(scroll.position());
            int rowRight = x + width;

            if (maxScroll() > 0) {
                rowRight = x + width - BAR - 2;
            }

            ui.enableScissor(x, top, rowRight, bottom);

            for (int i = 0; i < path.size(); i++) {
                String name = path.get(i);
                int rowTop = top + i * ROW - offset;

                if (rowTop + ROW <= top || rowTop >= bottom) {
                    continue;
                }

                boolean own = owned.test(name);
                boolean hover = hovered && mouseX < rowRight && mouseY >= Math.max(rowTop, top)
                        && mouseY < Math.min(rowTop + ROW, bottom);
                int color = UiTheme.MUTED;

                if (own) {
                    color = UiTheme.TEXT;
                }

                if (hover) {
                    hoveredRow = name;
                    ui.fill(x, rowTop, rowRight, rowTop + ROW, UiTheme.withAlpha(0xFFFFFF, 0x18));
                }

                String label = (i + 1) + ". " + renderer.trimToWidth(name, rowRight - x - 24);

                if (i == path.size() - 1) {
                    label = label + " (HQ)";
                }

                ui.drawTextWithShadow(renderer, label, x + 2, rowTop + 2, color);

                if (hover && own) {
                    MapTooltipBox.offer(MapTooltipBox.of(List.of(Text.literal(name), Text.literal("Click to open")
                            .withColor(UiTheme.MUTED & 0xFFFFFF))));
                } else if (hover) {
                    MapTooltipBox.offer(MapTooltipBox.of(List.of(Text.literal(name), Text.literal("Not your guild's")
                            .withColor(UiTheme.MUTED & 0xFFFFFF))));
                }
            }

            ui.disableScissor();
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!visible || !contains((int) mx, (int) my)) {
                return false;
            }

            if (super.mouseClicked(mx, my, button)) {
                return true;
            }

            if (routesOpen && hoveredRow != null && owned.test(hoveredRow) && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
                openTerritory.accept(hoveredRow);
            }

            return true;
        }
    }

    /** The territory's Resources item: production and storage per resource, treasury bonus and its next tier */
    private final class ResourcesPage extends Widget {
        private static final int ROW = 11;
        private static final String[] NAMES = {"Emeralds", "Ore", "Wood", "Fish", "Crops"};
        private static final String[] TYPES = {"EMERALDS", "ORE", "WOOD", "FISH", "CROPS"};

        ResourcesPage() {
            super(0, 0, WIDTH, ROW * (TYPES.length + 1) + 6 + ROW * 2);
        }

        @Override
        public boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        }

        @Override
        protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
            TerritorySession.Resources resources = TerritorySession.resources();

            if (resources == null) {
                ui.drawTextWithShadow(renderer, "Reading the resources...", x, y + 1, UiTheme.MUTED);

                return;
            }

            int productionRight = x + 82;
            int storedRight = x + 130;
            ui.drawTextWithShadow(renderer, "Prod.", productionRight - renderer.getWidth("Prod."), y + 1, UiTheme.MUTED);
            ui.drawTextWithShadow(renderer, "Stored", storedRight - renderer.getWidth("Stored"), y + 1, UiTheme.MUTED);
            ui.drawTextWithShadow(renderer, "Moving", x + width - renderer.getWidth("Moving") - 1, y + 1, UiTheme.MUTED);

            for (int i = 0; i < TYPES.length; i++) {
                TerritorySession.ResourceLine line = null;

                for (TerritorySession.ResourceLine l : resources.lines()) {
                    if (l.type().equals(TYPES[i])) {
                        line = l;
                    }
                }

                int top = y + (i + 1) * ROW + 1;
                ui.drawTextWithShadow(renderer, NAMES[i], x, top, resourceColor.applyAsInt(TYPES[i]));

                if (line == null) {
                    continue;
                }

                int color = UiTheme.TEXT;

                if (line.perHour() <= 0) {
                    color = UiTheme.MUTED;
                }

                String production = "+" + UsagePanel.compact(line.perHour()) + "/h";
                String stored = UsagePanel.compact(line.stored()) + "/" + UsagePanel.compact(line.capacity());
                int storedColor = color;

                if (line.capacity() > 0 && line.stored() >= line.capacity()) {
                    storedColor = 0xFFFFD166;
                }

                ui.drawTextWithShadow(renderer, production, productionRight - renderer.getWidth(production), top, color);
                ui.drawTextWithShadow(renderer, stored, storedRight - renderer.getWidth(stored), top, storedColor);
                String traversing = UsagePanel.compact(line.traversing());
                int traversingColor = UiTheme.TEXT;

                if (line.traversing() <= 0) {
                    traversingColor = UiTheme.MUTED;
                }

                ui.drawTextWithShadow(renderer, traversing, x + width - renderer.getWidth(traversing) - 1, top, traversingColor);

                if (hovered && mouseY >= top - 1 && mouseY < top + ROW - 1) {
                    MapTooltipBox.offer(MapTooltipBox.of(List.of(
                            Text.literal(NAMES[i]).withColor(resourceColor.applyAsInt(TYPES[i]) & 0xFFFFFF),
                            Text.literal("Production: +" + UsagePanel.full(line.perHour()) + " / h"),
                            Text.literal("Stored: " + UsagePanel.full(line.stored()) + " / " + UsagePanel.full(line.capacity())),
                            Text.literal("Traversing: " + UsagePanel.full(line.traversing())),
                            Text.literal("On its way to the headquarters; takes no storage").withColor(UiTheme.MUTED & 0xFFFFFF))));
                }
            }

            int top = y + (TYPES.length + 1) * ROW + 6;
            String bonus = resources.bonus();
            String next = resources.nextTier();

            if (bonus.isEmpty()) {
                bonus = "?";
            }

            if (next.isEmpty()) {
                next = "-";
            }

            ui.drawTextWithShadow(renderer, "Treasury bonus", x, top, UiTheme.MUTED);
            ui.drawTextWithShadow(renderer, bonus, x + width - renderer.getWidth(bonus) - 1, top, 0xFFFF77FF);
            ui.drawTextWithShadow(renderer, "Next tier in", x, top + ROW, UiTheme.MUTED);
            ui.drawTextWithShadow(renderer, next, x + width - renderer.getWidth(next) - 1, top + ROW, UiTheme.TEXT);
        }
    }

    /** Tax and ally tax sliders; dragging only moves the slider, the value is sent on release */
    private static final class TaxPage extends Widget {
        private final TextLabel taxLabel = new TextLabel("");
        private final TextLabel allyLabel = new TextLabel("");
        private final TaxSlider taxSlider = new TaxSlider(false);
        private final TaxSlider allySlider = new TaxSlider(true);

        TaxPage() {
            super(0, 0, WIDTH, 58);
            addChild(taxLabel);
            addChild(taxSlider);
            addChild(allyLabel);
            addChild(allySlider);
        }

        @Override
        public boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        }

        @Override
        protected void drawBackground(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            taxLabel.text(taxSlider.label()).tooltip(List.of(Text.literal("Shift while releasing: every territory")));
            allyLabel.text(allySlider.label()).tooltip(List.of(Text.literal("Shift while releasing: every territory")));
            taxLabel.setBounds(x, y, width, 10);
            taxSlider.setBounds(x, y + 11, width, 16);
            allyLabel.setBounds(x, y + 30, width, 10);
            allySlider.setBounds(x, y + 41, width, 16);
        }

        @Override
        protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) { ; }
    }

    /** WynnExtras' slider over 5 to 70 percent */
    private static final class TaxSlider extends PlannerSlider {
        private final boolean ally;
        private final int[] dragged;

        TaxSlider(boolean ally) {
            this(ally, new int[]{-1});
        }

        private TaxSlider(boolean ally, int[] dragged) {
            super(0, 0, WIDTH, 16, () -> shown(ally, dragged), () -> TerritorySession.TAX_MAX - TerritorySession.TAX_MIN,
                    v -> dragged[0] = v + TerritorySession.TAX_MIN);
            this.ally = ally;
            this.dragged = dragged;
            setOnRelease(this::commit);
        }

        private static int shown(boolean ally, int[] dragged) {
            if (dragged[0] >= 0) {
                return dragged[0] - TerritorySession.TAX_MIN;
            }

            return Math.max(0, current(ally) - TerritorySession.TAX_MIN);
        }

        private static int current(boolean ally) {
            TerritorySession.Taxes taxes = TerritorySession.taxes();

            if (ally) {
                return taxes.ally();
            }

            return taxes.tax();
        }

        String label() {
            String name = "Tax";

            if (ally) {
                name = "Ally tax";
            }

            int value = dragged[0];

            if (value < 0) {
                value = current(ally);
            }

            if (value < 0) {
                return name + ": ?";
            }

            return name + ": " + value + "%";
        }

        private void commit() {
            if (dragged[0] >= 0 && dragged[0] != current(ally)) {
                TerritorySession.tax(ally, dragged[0], shiftDown());
            }

            dragged[0] = -1;
        }

        @Override
        public boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        }
    }
}
