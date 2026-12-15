package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.features.buildplanner.gui.PlannerScrollbar;
import julianh06.wynnextras.features.buildplanner.gui.ThemedButton;
import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.features.guildmap.data.EconomyPreview;
import julianh06.wynnextras.features.guildmap.data.GuildUsage;
import julianh06.wynnextras.features.guildmap.data.TerritorySession;
import julianh06.wynnextras.features.guildmap.map.TerritoryDefence;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.utils.UI.SmoothScroll;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/** Economy changes in memory: what they do to production, usage and towers, a commit, undo and redo, and saves */
public class PreviewPanel extends MovableModal {
    private static final int WIDTH = 260, ROW = 11, BUTTON = 16, GAP = 4, LIST_ROWS = 8, SCROLLBAR = 4;
    private static final int GREEN = 0xFF55FF55, LIGHT_RED = 0xFFFF9090;

    private final Content content = new Content();
    private final IntUnaryOperator resourceColor;
    private boolean editingClaim;
    private List<Text> tooltip;

    public PreviewPanel(int x, int y, IntUnaryOperator resourceColor) {
        super("Economy preview", x, y, WIDTH + 12, 200, LayoutBox.column().align(LayoutBox.Align.STRETCH));
        this.resourceColor = resourceColor;
        body().add(content, 100, 1);
        resizable(false);
    }

    /** While on, clicking a territory on the map adds it to the preview's claim or takes it out */
    public boolean editingClaim() {
        return visible && editingClaim && EconomyPreview.active();
    }

    public void stopEditingClaim() {
        editingClaim = false;
    }

    public List<Text> hoveredTooltip() {
        if (!visible) {
            return null;
        }

        return tooltip;
    }

    public void update() {
        String editing = EconomyPreview.editing();

        if (editing != null) {
            title("Preview: " + editing);
        } else {
            title("Economy preview");
        }

        int height = content.measure();
        content.setSize(WIDTH, height);
        body().clear();
        body().add(content, height, 0);
        setSize(WIDTH + 12, 18 + 6 + height + 6);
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

    private static String compact(long value) {
        return UsagePanel.compact(value);
    }

    private static String signed(long value) {
        if (value > 0) {
            return "+" + compact(value);
        }

        return compact(value);
    }

    private final class Content extends Widget {
        private final ThemedButton toggle, undo, redo, claim, discard, commit;
        // Clickable spots of the lists, rebuilt every frame: x1, y1, x2, y2 and what a click does
        private final List<Object[]> spots = new ArrayList<>();
        private final SmoothScroll scroll = new SmoothScroll();
        private final PlannerScrollbar scrollbar = new PlannerScrollbar(scroll, 8);

        Content() {
            super(0, 0, WIDTH, 100);
            toggle = new ThemedButton(0, 0, 62, BUTTON, Text.literal("Preview"), this::onToggle);
            undo = new ThemedButton(0, 0, 40, BUTTON, Text.literal("Undo"), EconomyPreview::undo);
            undo.setHoverText(Text.literal("Undo (Ctrl+Z)"));
            redo = new ThemedButton(0, 0, 40, BUTTON, Text.literal("Redo"), EconomyPreview::redo);
            redo.setHoverText(Text.literal("Redo (Ctrl+Shift+Z)"));
            claim = new ThemedButton(0, 0, 62, BUTTON, Text.literal("Claim"), () -> editingClaim = !editingClaim);
            claim.setHoverText(Text.literal("Click territories on the map to add them to the preview or take them out"));
            discard = new ThemedButton(0, 0, 48, BUTTON, Text.literal("Discard"), EconomyPreview::discard);
            discard.setHoverText(Text.literal("Drop every change; undo brings them back"));
            commit = new ThemedButton(0, 0, WIDTH, BUTTON, Text.literal("Commit"), this::onCommit);
            addChild(toggle);
            addChild(undo);
            addChild(redo);
            addChild(claim);
            addChild(discard);
            addChild(commit);
            addChild(scrollbar);
        }

        private void onToggle() {
            EconomyPreview.active(!EconomyPreview.active());

            if (!EconomyPreview.active()) {
                editingClaim = false;
            }
        }

        private void onCommit() {
            if (EconomyPreview.commit()) {
                editingClaim = false;
            }
        }

        private TextRenderer renderer() {
            return MinecraftClient.getInstance().textRenderer;
        }

        private int tw(String text) {
            return Math.round(renderer().getWidth(text) * ui.getScaleFactorF());
        }

        private List<String[]> listLines() {
            List<String[]> lines = new ArrayList<>();

            for (String t : EconomyPreview.added()) {
                lines.add(new String[]{"added", t});
            }

            for (String t : EconomyPreview.removed()) {
                lines.add(new String[]{"removed", t});
            }

            if (EconomyPreview.hqChanged()) {
                lines.add(new String[]{"hq", EconomyPreview.hq()});
            }

            List<EconomyPreview.Change> changes = EconomyPreview.changes();

            for (int i = 0; i < changes.size(); i++) {
                lines.add(new String[]{"change", Integer.toString(i)});
            }

            return lines;
        }

        private String towerTerritory() {
            String open = TerritorySession.territory();

            if (open == null || !EconomyPreview.inClaim(open)) {
                return null;
            }

            return open;
        }

        int measure() {
            int h = BUTTON + GAP;
            h += ROW * 6 + GAP;

            if (towerTerritory() != null) {
                h += ROW * 3 + GAP;
            }

            int lines = Math.max(1, Math.min(LIST_ROWS, listLines().size()));
            h += ROW + lines * ROW + GAP;
            h += BUTTON;

            return h;
        }

        @Override
        public boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        }

        @Override
        protected void drawBackground(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            boolean on = EconomyPreview.active();
            int left = x;
            toggle.setBounds(left, y, 62, BUTTON);
            left += 62 + 2;
            undo.setBounds(left, y, 40, BUTTON);
            left += 40 + 2;
            redo.setBounds(left, y, 40, BUTTON);
            left += 40 + 2;
            claim.setBounds(left, y, 62, BUTTON);
            left += 62 + 2;
            discard.setBounds(left, y, x + width - left, BUTTON);

            if (on) {
                toggle.setMessage(Text.literal("Preview on"));
                toggle.setHoverText(Text.literal("Changes stay in memory; click to show the game's economy again"));
            } else {
                toggle.setMessage(Text.literal("Preview off"));
                toggle.setHoverText(Text.literal("Turn on to make economy changes in memory first"));
            }

            toggle.setSelected(on);
            undo.setEnabled(on && EconomyPreview.canUndo());
            redo.setEnabled(on && EconomyPreview.canRedo());
            claim.setEnabled(on);
            claim.setSelected(editingClaim && on);
            discard.setEnabled(on && !EconomyPreview.empty());
            String blocker = EconomyPreview.commitBlocker();
            int count = EconomyPreview.changes().size();
            commit.setMessage(Text.literal("Commit " + count + " change" + plural(count)));
            commit.setEnabled(on && blocker == null && TerritorySession.status() != TerritorySession.Status.STALLED);

            if (blocker != null) {
                commit.setHoverText(Text.literal(blocker));
            } else {
                commit.setHoverText(Text.literal("Queue every change in game"));
            }

            commit.setBounds(x, y + height - BUTTON, width, BUTTON);
            scroll.clamp(0, maxScroll());
            scroll.update(tickDelta);
            scrollbar.configure(x + width - SCROLLBAR, listTop(), SCROLLBAR, LIST_ROWS * ROW, maxScroll());
        }

        @Override
        protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            TextRenderer r = renderer();
            spots.clear();
            int top = y + BUTTON + GAP;
            top = drawOutcome(r, top, mouseX, mouseY);
            String tower = towerTerritory();

            if (tower != null) {
                top = drawTower(r, tower, top);
            }

            drawList(r, top, mouseX, mouseY);
        }

        private int drawOutcome(TextRenderer r, int top, int mouseX, int mouseY) {
            int[] columns = {x + 80, x + 145, x + width};
            ui.drawTextWithShadow(r, "Net / h", x, top, UiTheme.MUTED);
            right(r, "Now", columns[0], top, UiTheme.MUTED);
            right(r, "Preview", columns[1], top, UiTheme.MUTED);
            right(r, "Change", columns[2], top, UiTheme.MUTED);
            EconomyPreview.Outcome before = EconomyPreview.before();
            EconomyPreview.Outcome after = EconomyPreview.after();

            for (int i = 0; i < GuildUsage.RESOURCES.size(); i++) {
                String type = GuildUsage.RESOURCES.get(i);
                int rowTop = top + (i + 1) * ROW;
                long now = before.net(type), then = after.net(type);
                long change = then - now;
                int changeColor = UiTheme.MUTED;

                if (change > 0) {
                    changeColor = GREEN;
                } else if (change < 0) {
                    changeColor = LIGHT_RED;
                }

                ui.drawTextWithShadow(r, GuildUsage.displayName(type), x, rowTop, resourceColor.applyAsInt(i));
                right(r, compact(now), columns[0], rowTop, color(now));
                right(r, compact(then), columns[1], rowTop, color(then));
                right(r, signed(change), columns[2], rowTop, changeColor);

                if (hovered && mouseY >= rowTop - 1 && mouseY < rowTop + ROW - 1 && mouseX >= x && mouseX < x + width) {
                    List<Text> lines = new ArrayList<>();
                    lines.add(Text.literal(GuildUsage.displayName(type)).withColor(resourceColor.applyAsInt(i) & 0xFFFFFF));
                    lines.add(Text.literal("Production: " + UsagePanel.full(before.production().get(type)) + " -> "
                            + UsagePanel.full(after.production().get(type)) + " / h"));
                    lines.add(Text.literal("Usage: " + UsagePanel.full(before.usage().get(type)) + " -> "
                            + UsagePanel.full(after.usage().get(type)) + " / h"));
                    long capacityNow = before.hqCapacity().getOrDefault(type, 0L);
                    long capacityThen = after.hqCapacity().getOrDefault(type, 0L);

                    if (capacityNow != capacityThen) {
                        lines.add(Text.literal("HQ storage: " + UsagePanel.full(capacityNow) + " -> " + UsagePanel.full(capacityThen)));
                    }

                    if (before.territories() != after.territories()) {
                        lines.add(Text.literal("Territories: " + before.territories() + " -> " + after.territories()));
                    }

                    lines.add(Text.literal("Worked out by the static engine from upgrade levels")
                            .withColor(UiTheme.MUTED & 0xFFFFFF));
                    tooltip = lines;
                }
            }

            return top + ROW * 6 + GAP;
        }

        private int drawTower(TextRenderer r, String territory, int top) {
            TerritoryDefence.Stats now = EconomyPreview.tower(territory, false);
            TerritoryDefence.Stats then = EconomyPreview.tower(territory, true);
            ui.drawTextWithShadow(r, r.trimToWidth(territory, Math.round(width / ui.getScaleFactorF())), x, top, UiTheme.TEXT);

            if (now == null || then == null) {
                ui.drawTextWithShadow(r, "  No route data for its links", x, top + ROW, UiTheme.MUTED);

                return top + ROW * 3 + GAP;
            }

            String dps = compact(Math.round(now.dpsLow())) + "-" + compact(Math.round(now.dpsHigh())) + " -> "
                    + compact(Math.round(then.dpsLow())) + "-" + compact(Math.round(then.dpsHigh()));
            String ehp = compact(Math.round(now.ehp())) + " -> " + compact(Math.round(then.ehp()));
            ui.drawTextWithShadow(r, "  DPS", x, top + ROW, UiTheme.MUTED);
            right(r, dps, x + width, top + ROW, trend(then.dpsHigh() - now.dpsHigh()));
            ui.drawTextWithShadow(r, "  EHP", x, top + ROW * 2, UiTheme.MUTED);
            right(r, ehp, x + width, top + ROW * 2, trend(then.ehp() - now.ehp()));

            return top + ROW * 3 + GAP;
        }

        /** Where the list's rows start, below its header */
        private int listTop() {
            int top = y + BUTTON + GAP + ROW * 6 + GAP;

            if (towerTerritory() != null) {
                top += ROW * 3 + GAP;
            }

            return top + ROW;
        }

        private int maxScroll() {
            return Math.max(0, listLines().size() * ROW - LIST_ROWS * ROW);
        }

        private void drawList(TextRenderer r, int top, int mouseX, int mouseY) {
            List<String[]> lines = listLines();
            List<EconomyPreview.Change> changes = EconomyPreview.changes();
            String header = "Changes";

            if (!lines.isEmpty()) {
                header = "Changes (" + lines.size() + ")";
            }

            ui.drawTextWithShadow(r, header, x, top, UiTheme.MUTED);

            if (lines.isEmpty()) {
                String empty = "None yet: open a territory and change its upgrades";

                if (!EconomyPreview.active()) {
                    empty = "Turn the preview on to start";
                }

                ui.drawTextWithShadow(r, empty, x, top + ROW, UiTheme.MUTED);

                return;
            }

            int listTop = top + ROW;
            int listBottom = listTop + Math.min(LIST_ROWS, lines.size()) * ROW;
            int right = x + width;

            if (maxScroll() > 0) {
                right = x + width - SCROLLBAR - 2;
            }

            int offset = Math.round(scroll.position());
            ui.enableScissor(x, listTop - 1, right, listBottom);

            for (int i = 0; i < lines.size(); i++) {
                String[] line = lines.get(i);
                int rowTop = listTop + i * ROW - offset + 1;

                if (rowTop + ROW <= listTop || rowTop >= listBottom) {
                    continue;
                }

                String text;
                int color = UiTheme.TEXT;
                Runnable undoIt;

                switch (line[0]) {
                    case "added" -> {
                        text = "+ " + line[1] + " (claimed)";
                        color = GREEN;
                        undoIt = () -> EconomyPreview.toggleClaim(line[1]);
                    }

                    case "removed" -> {
                        text = "- " + line[1] + " (dropped)";
                        color = LIGHT_RED;
                        undoIt = () -> EconomyPreview.toggleClaim(line[1]);
                    }

                    case "hq" -> {
                        text = "HQ -> " + line[1];
                        color = 0xFFFFD166;
                        undoIt = EconomyPreview::revertHq;
                    }

                    default -> {
                        EconomyPreview.Change c = changes.get(Integer.parseInt(line[1]));
                        text = c.territory() + ": " + c.action().label() + " " + c.from() + " -> " + c.to();

                        if (c.to() < c.from()) {
                            color = LIGHT_RED;
                        }

                        undoIt = () -> EconomyPreview.revert(c);
                    }
                }

                int crossX = right - tw("x") - 2;
                ui.drawTextWithShadow(r, r.trimToWidth(text, Math.round((right - x - 14) / ui.getScaleFactorF())), x, rowTop, color);
                boolean overCross = hovered && mouseX >= crossX - 3 && mouseX < right && mouseY >= Math.max(rowTop - 1, listTop)
                        && mouseY < Math.min(rowTop + ROW - 1, listBottom);
                int crossColor = UiTheme.MUTED;

                if (overCross) {
                    crossColor = LIGHT_RED;
                    tooltip = List.of(Text.literal("Undo this change"));
                }

                ui.drawTextWithShadow(r, "x", crossX, rowTop, crossColor);
                spots.add(new Object[]{crossX - 3, Math.max(rowTop - 1, listTop), right, Math.min(rowTop + ROW - 1, listBottom), undoIt});
            }

            ui.disableScissor();
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!visible) {
                return false;
            }

            if (super.mouseClicked(mx, my, button)) {
                return true;
            }

            if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                return false;
            }

            for (Object[] spot : spots) {
                if (mx >= (int) spot[0] && my >= (int) spot[1] && mx < (int) spot[2] && my < (int) spot[3]) {
                    MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
                    ((Runnable) spot[4]).run();

                    return true;
                }
            }

            return false;
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double delta) {
            if (visible && contains((int) mx, (int) my)) {
                scroll.move((float) (-delta * ROW), 0, maxScroll());

                return true;
            }

            return super.mouseScrolled(mx, my, delta);
        }

        private void right(TextRenderer r, String text, int rightEdge, int top, int color) {
            ui.drawTextWithShadow(r, text, rightEdge - tw(text), top, color);
        }

        private int color(long net) {
            if (net < 0) {
                return LIGHT_RED;
            }

            return UiTheme.TEXT;
        }

        private int trend(double change) {
            if (change > 0.5) {
                return GREEN;
            }

            if (change < -0.5) {
                return LIGHT_RED;
            }

            return UiTheme.TEXT;
        }
    }

    private static String plural(int n) {
        if (n == 1) {
            return "";
        }

        return "s";
    }
}
