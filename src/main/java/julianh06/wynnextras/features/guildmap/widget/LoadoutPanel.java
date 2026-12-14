package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.features.buildplanner.gui.PlannerScrollbar;
import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.features.guildmap.data.TerritorySession;
import julianh06.wynnextras.features.guildmap.data.TerritorySession.Loadout;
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
import java.util.function.Consumer;

/** The guild's territory loadouts */
public class LoadoutPanel extends MovableModal {
    public static final int WIDTH = 180;
    private static final int ROW = 12, MAX_ROWS = 10, BAR = 4, STATUS_HEIGHT = 10;
    private static final int PICKED_COLOR = 0xFF7BD88F;

    private final TextLabel status = new TextLabel("");
    private final Rows rows = new Rows();
    private Consumer<Loadout> onPick = loadout -> { ; };
    private Consumer<Loadout> onEdit = loadout -> { ; };
    private String picked;
    private boolean statusShown = true;

    public LoadoutPanel(int x, int y) {
        super("Loadouts", x, y, WIDTH, 60, LayoutBox.column().gap(3).align(LayoutBox.Align.STRETCH));
        status.secondary();
        body().add(status, STATUS_HEIGHT, 0);
        body().add(rows, 0, 1);
        resizable(false);
    }

    public LoadoutPanel onPick(Consumer<Loadout> onPick) {
        this.onPick = onPick;

        return this;
    }

    public LoadoutPanel onEdit(Consumer<Loadout> onEdit) {
        this.onEdit = onEdit;

        return this;
    }

    public void picked(String name) {
        picked = name;
    }

    @Override
    public boolean contains(int mouseX, int mouseY) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    public List<Text> hoveredTooltip() {
        if (!visible) {
            return null;
        }

        return rows.hoverLines;
    }

    public void update() {
        List<Loadout> loadouts = TerritorySession.loadouts();
        String text;

        if (TerritorySession.loadoutsLoading() && !TerritorySession.loadoutsRead()) {
            text = "Reading the loadouts...";
        } else if (TerritorySession.loadoutsLoading()) {
            text = "Refreshing...";
        } else if (TerritorySession.pending() > 0) {
            text = "Applying, " + TerritorySession.pending() + " queued...";
        } else if (loadouts.isEmpty()) {
            text = "No loadouts saved";
        } else {
            text = "";
        }

        status.text(text);
        boolean withStatus = !text.isEmpty();

        // The status line only takes room while it has something to say
        if (withStatus != statusShown) {
            statusShown = withStatus;
            body().clear();

            if (withStatus) {
                body().add(status, STATUS_HEIGHT, 0);
            }

            body().add(rows, 0, 1);
        }

        int statusRoom = 0;

        if (withStatus) {
            statusRoom = STATUS_HEIGHT + 3;
        }

        int shown = Math.max(1, Math.min(MAX_ROWS, loadouts.size()));
        setSize(WIDTH, 18 + 6 + statusRoom + shown * ROW + 6);
    }

    private final class Rows extends Widget {
        private final SmoothScroll scroll = new SmoothScroll();
        private final PlannerScrollbar scrollbar = new PlannerScrollbar(scroll, 8);
        private List<Text> hoverLines;
        private Loadout hoveredLoadout;

        Rows() {
            super(0, 0, WIDTH, ROW);
            addChild(scrollbar);
        }

        @Override
        public boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        }

        private int maxScroll() {
            return Math.max(0, TerritorySession.loadouts().size() * ROW - height);
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double delta) {
            if (!visible || !contains((int) mx, (int) my)) {
                return false;
            }

            scroll.move((float) (-delta * ROW), 0, maxScroll());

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
            TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
            List<Loadout> loadouts = TerritorySession.loadouts();
            hoverLines = null;
            hoveredLoadout = null;
            int right = x + width;

            if (maxScroll() > 0) {
                right = x + width - BAR - 2;
            }

            int offset = Math.round(scroll.position());
            ui.enableScissor(x, y, right, y + height);

            for (int i = 0; i < loadouts.size(); i++) {
                Loadout loadout = loadouts.get(i);
                int top = y + i * ROW - offset;

                if (top + ROW <= y || top >= y + height) {
                    continue;
                }

                boolean hover = hovered && mouseX < right && mouseY >= Math.max(top, y) && mouseY < Math.min(top + ROW, y + height);
                boolean isPicked = loadout.name().equals(picked);
                int color = UiTheme.TEXT;

                if (isPicked) {
                    color = PICKED_COLOR;
                    ui.fill(x, top, right, top + ROW, UiTheme.withAlpha(PICKED_COLOR, 0x30));
                }

                if (hover) {
                    hoveredLoadout = loadout;
                    hoverLines = tooltip(loadout);
                    ui.fill(x, top, right, top + ROW, UiTheme.withAlpha(0xFFFFFF, 0x18));
                }

                ui.drawTextWithShadow(renderer, renderer.trimToWidth(loadout.name(), right - x - 4), x + 2, top + 2, color);
            }

            ui.disableScissor();
        }

        private List<Text> tooltip(Loadout loadout) {
            TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
            List<Text> lines = new ArrayList<>();
            lines.add(Text.literal(loadout.name()).withColor(0xFF77FF));

            if (!loadout.description().isEmpty()) {
                String description = String.join(" ", loadout.description());

                for (var line : renderer.wrapLines(Text.literal(description), 200)) {
                    StringBuilder sb = new StringBuilder();
                    line.accept((index, style, codePoint) -> {
                        sb.appendCodePoint(codePoint);

                        return true;
                    });
                    lines.add(Text.literal(sb.toString()).withColor(UiTheme.MUTED & 0xFFFFFF));
                }
            }

            if (!loadout.cost().isEmpty()) {
                lines.add(Text.literal("Total cost (per hour):").withColor(0xFF77FF));

                for (String cost : loadout.cost()) {
                    lines.add(Text.literal("  " + cost));
                }
            }

            return lines;
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!visible || !contains((int) mx, (int) my)) {
                return false;
            }

            if (super.mouseClicked(mx, my, button)) {
                return true;
            }

            if (hoveredLoadout != null && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
                onPick.accept(hoveredLoadout);
            } else if (hoveredLoadout != null && button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
                onEdit.accept(hoveredLoadout);
            }

            return true;
        }
    }
}
